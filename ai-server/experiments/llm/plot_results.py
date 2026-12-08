import argparse,csv,statistics
from pathlib import Path
import matplotlib.pyplot as plt
p=argparse.ArgumentParser();p.add_argument('folder',type=Path);a=p.parse_args()
rows=list(csv.DictReader((a.folder/'metrics.csv').open(encoding='utf-8-sig')))
groups={}
for r in rows: groups.setdefault(r['model']+' '+r['mode'],[]).append(r)
summary=[]
for name,g in groups.items():
    def avg(k):
        vals=[float(r[k]) for r in g if r[k] not in ('','None')];return statistics.mean(vals) if vals else None
    j=[r for r in g if r['json_valid']!='']
    summary.append(dict(condition=name,n=len(g),wall_s=avg('wall_s'),tokens_s=avg('tokens_s'),system_ram_delta_mib=avg('system_ram_delta_mib'),json_pct=100*sum(r['json_valid']=='True' for r in j)/len(j) if j else None,auto_pct=100*sum(r['auto_pass']=='True' for r in g)/len(g)))
with (a.folder/'summary.csv').open('w',encoding='utf-8-sig',newline='') as f:
    w=csv.DictWriter(f,fieldnames=list(summary[0]));w.writeheader();w.writerows(summary)
for i,(key,label) in enumerate([('wall_s','Mean wall time (s)'),('tokens_s','Mean generation tokens/s'),('system_ram_delta_mib','Mean peak system RAM increase (MiB)'),('json_pct','JSON checks passed (%)'),('auto_pct','Automatic checks passed (%)')],1):
    s=[r for r in summary if r[key] is not None];fig,ax=plt.subplots(figsize=(10,5));ax.barh([r['condition'] for r in s],[r[key] for r in s]);ax.set_xlabel(label);ax.invert_yaxis();fig.tight_layout();fig.savefig(a.folder/f'{i:02d}_{key}.png',dpi=180);plt.close(fig)
fig,ax=plt.subplots(figsize=(9,5))
for r in summary:
    ax.scatter(r['wall_s'],r['auto_pct']);ax.annotate(r['condition'],(r['wall_s'],r['auto_pct']),fontsize=8)
ax.set(xlabel='Mean wall time (s)',ylabel='Automatic checks passed (%)');fig.tight_layout();fig.savefig(a.folder/'06_tradeoff.png',dpi=180)
