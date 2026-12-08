"""Compare Gemini against the exact prompts used in the completed local benchmark."""
import argparse, csv, json, time
from datetime import datetime
from pathlib import Path
import benchmark as b
from app.core.config import get_settings
from app.services import gemini
from google.genai import types


def main():
    p=argparse.ArgumentParser(); p.add_argument('batch',type=Path); a=p.parse_args()
    if not gemini.has_api_key(): p.error('GEMINI_API_KEY is missing in ai-server/.env')
    rows=[json.loads(s) for s in (a.batch/'responses.jsonl').read_text(encoding='utf-8-sig').splitlines() if s.strip()]
    tasks={t['id']:t for t in b.tasks()}
    selected=[r for r in rows if r['model']=='gemma4:e2b' and r['mode']=='OFF' and r['start_type']=='warm' and r['repeat']==1]
    if len(selected)!=10 or len({(r['scenario'],r['prompt_variant']) for r in selected})!=10: p.error('Expected 10 unique archived warm prompts')
    out=a.batch.parent/('gemini_'+datetime.now().strftime('%Y%m%d_%H%M%S'));out.mkdir()
    settings=get_settings(); client=gemini._get_client(); results=[]
    for i,r in enumerate(selected,1):
        t=tasks[r['scenario']]; model=(settings.chat_models if t['kind']=='chat' else settings.decision_models)[0]
        cfg=dict(temperature=0,max_output_tokens=512)
        if r['system']: cfg['system_instruction']=r['system']
        if t['schema']: cfg['response_mime_type']='application/json'
        if isinstance(t['schema'],dict): cfg['response_json_schema']=t['schema']
        print(f'{i}/10 {model} {r["scenario"]} {r["prompt_variant"]}',flush=True)
        start=time.perf_counter(); response=''; reason=''; error=''; version=None; inp=None; output=None; thoughts=None
        try:
            res=client.models.generate_content(model=model,contents=r['prompt'],config=types.GenerateContentConfig(**cfg))
            response=res.text or ''; version=getattr(res,'model_version',None)
            if res.candidates: reason=str(getattr(res.candidates[0].finish_reason,'value',res.candidates[0].finish_reason))
            usage=res.usage_metadata
            if usage: inp=usage.prompt_token_count;output=usage.candidates_token_count;thoughts=getattr(usage,'thoughts_token_count',None)
        except Exception as e: error=type(e).__name__+' status='+str(getattr(e,'code','unknown'))
        elapsed=round(time.perf_counter()-start,3); structure,korean,hits=b.assess(t,response)
        complete=not error and reason=='STOP' and bool(response.strip())
        row=dict(model=model,model_version=version,scenario=r['scenario'],kind=t['kind'],prompt_variant=r['prompt_variant'],wall_s=elapsed,prompt_tokens=inp,output_tokens=output,thinking_tokens=thoughts,done_reason=reason,complete=complete,json_valid=structure,korean_present=korean,keyword_check=hits,auto_pass=bool(complete and structure is not False and korean and hits),error=error)
        results.append(row)
        with (out/'responses.jsonl').open('a',encoding='utf-8') as f: f.write(json.dumps(dict(row,response=response,prompt=r['prompt'],system=r['system']),ensure_ascii=False)+'\n')
        with (out/'metrics.csv').open('w',encoding='utf-8-sig',newline='') as f: w=csv.DictWriter(f,fieldnames=list(row));w.writeheader();w.writerows(results)
        print(elapsed,row['auto_pass'],error,flush=True)
    print('Saved:',out)
if __name__=='__main__': main()
