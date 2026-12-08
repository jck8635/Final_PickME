"""Reproducible synthetic-only regression benchmark; no real user records."""
import json
from pathlib import Path
from time import perf_counter
import numpy as np
import pandas as pd
import torch
from torch import nn
from sklearn.ensemble import RandomForestRegressor
from sklearn.model_selection import train_test_split
from sklearn.metrics import mean_absolute_error, mean_squared_error, r2_score
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt
import joblib

OUT = Path(__file__).resolve().parent / 'results'
FEATURES = ['budget_fit','condition_fit','preference_fit','past_satisfaction']
SEED = 42

def main():
    OUT.mkdir(exist_ok=True)
    rng = np.random.default_rng(SEED)
    torch.manual_seed(SEED)
    torch.set_num_threads(2)
    x = rng.uniform(0, 1, (10000, 4)).astype('float32')
    # Nonlinear synthetic label generator; noise represents unobserved factors.
    y = np.clip(1 + 4*(.30*x[:,0]+.30*x[:,1]+.20*x[:,2]+.10*x[:,3]+.10*x[:,1]*x[:,2]) - .45*(x[:,0]<.25) + rng.normal(0,.28,len(x)),1,5).astype('float32')
    df = pd.DataFrame(x, columns=FEATURES); df['satisfaction']=y
    df.to_csv(OUT/'synthetic_data.csv',index=False)
    a,b,c,d = train_test_split(x,y,test_size=.30,random_state=SEED)
    v,t,vy,ty = train_test_split(b,d,test_size=.5,random_state=SEED)
    rf=RandomForestRegressor(n_estimators=100,min_samples_leaf=5,random_state=SEED,n_jobs=2).fit(a,c)
    net=nn.Sequential(nn.Linear(4,32),nn.ReLU(),nn.Linear(32,16),nn.ReLU(),nn.Linear(16,1))
    opt=torch.optim.Adam(net.parameters(),lr=.003); loss=nn.MSELoss()
    ax,ay=torch.from_numpy(a),torch.from_numpy(c); vx,vy_t=torch.from_numpy(v),torch.from_numpy(vy)
    curves=[]; best=float('inf'); best_state=None
    for epoch in range(60):
        net.train()
        for ids in torch.randperm(len(a)).split(128):
            opt.zero_grad(); l=loss(net(ax[ids]).flatten(),ay[ids]); l.backward(); opt.step()
        net.eval()
        with torch.no_grad():
            tr=loss(net(ax).flatten(),ay).item(); va=loss(net(vx).flatten(),vy_t).item()
        curves.append([epoch+1,tr,va])
        if va<best:
            best=va; best_state={k:z.clone() for k,z in net.state_dict().items()}
    net.load_state_dict(best_state); net.eval()
    def mlp(z):
        with torch.no_grad(): return net(torch.from_numpy(z)).flatten().numpy()
    def baseline(z): return 1+4*(z@np.array([.35,.35,.20,.10]))
    rows=[]; preds={}
    for name,fn in [('Weighted baseline',baseline),('Random Forest',rf.predict),('MLP',mlp)]:
        vp=np.clip(fn(v),1,5); p=np.clip(fn(t),1,5); preds[name]=p
        start=perf_counter()
        for _ in range(10): fn(t)
        ms=(perf_counter()-start)*1000/10/len(t)
        rows.append(dict(model=name,val_mae=float(mean_absolute_error(vy,vp)),mae=float(mean_absolute_error(ty,p)),rmse=float(np.sqrt(mean_squared_error(ty,p))),r2=float(r2_score(ty,p)),batch_ms_per_row=ms))
    winner=min(rows,key=lambda r:r['val_mae'])['model']
    pd.DataFrame(rows).to_csv(OUT/'metrics.csv',index=False)
    pd.DataFrame(curves,columns=['epoch','train_mse','validation_mse']).to_csv(OUT/'learning_curve.csv',index=False)
    joblib.dump(rf,OUT/'random_forest.joblib'); torch.save(best_state,OUT/'mlp.pt')
    # Export MLP as plain JSON for dependency-free production inference if selected.
    layers=[{'weight':m.weight.detach().tolist(),'bias':m.bias.detach().tolist()} for m in net if isinstance(m,nn.Linear)]
    (OUT/'mlp_weights.json').write_text(json.dumps(layers))
    (OUT/'summary.json').write_text(json.dumps(dict(seed=SEED,split=[7000,1500,1500],selected=winner,metrics=rows,synthetic_only=True),indent=2))
    def save(name): plt.tight_layout(); plt.savefig(OUT/name,dpi=180); plt.close()
    plt.hist(y,bins=25); plt.xlabel('Synthetic satisfaction (1–5)'); plt.ylabel('Count'); plt.title('Synthetic label distribution (n=10,000)'); save('01_distribution.png')
    plt.imshow(df.corr(),vmin=-1,vmax=1,cmap='coolwarm'); plt.colorbar(); plt.xticks(range(5),df.columns,rotation=35,ha='right'); plt.yticks(range(5),df.columns); plt.title('Synthetic feature correlations'); save('02_correlation.png')
    z=np.array(curves); plt.plot(z[:,0],z[:,1],label='Train'); plt.plot(z[:,0],z[:,2],label='Validation'); plt.legend(); plt.xlabel('Epoch'); plt.ylabel('MSE'); plt.title('MLP learning curve'); save('03_learning.png')
    plt.barh(FEATURES,rf.feature_importances_); plt.xlabel('Impurity-based importance'); plt.title('Random Forest feature importance'); save('04_importance.png')
    plt.bar([r['model'] for r in rows],[r['mae'] for r in rows]); plt.ylabel('Test MAE (lower is better)'); plt.title('Synthetic held-out test comparison'); save('05_comparison.png')
    plt.scatter(ty,preds[winner],s=7,alpha=.25); plt.plot([1,5],[1,5],'--'); plt.xlabel('Synthetic actual'); plt.ylabel('Prediction'); plt.title(f'{winner}: held-out predictions'); save('06_predictions.png')
    print(json.dumps(dict(selected=winner,metrics=rows),indent=2))

if __name__=='__main__': main()
