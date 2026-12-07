import { useState } from 'react';
import { api } from '../api/client';
import './SatisfactionPrediction.css';

const fields = [
  ['budget_fit', '예산 충족도'], ['condition_fit', '조건 충족도'],
  ['preference_fit', '선호도 일치도'], ['past_satisfaction', '유사한 과거 선택 만족도'],
] as const;

export default function SatisfactionPrediction({ options }: { options: string[] }) {
  const [values, setValues] = useState<Record<string, number>>({});
  const [scores, setScores] = useState<number[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [expanded, setExpanded] = useState(true);
  const complete = options.length > 0 && options.every((_, i) => fields.every(([k]) => values[`${i}:${k}`] !== undefined));
  const best = scores.length ? Math.max(...scores) : null;
  function update(key: string, raw: string) {
    setValues(prev => { const next = {...prev}; if(raw === '') delete next[key]; else next[key] = Math.max(0, Math.min(100, Number(raw))); return next; });
    setScores([]); setError('');
  }
  function defaults() {
    setValues(prev => { const next = {...prev}; options.forEach((_,i) => fields.forEach(([k]) => { next[`${i}:${k}`] ??= 50; })); return next; });
    setScores([]); setError('');
  }
  async function run() {
    if (!complete || busy) return;
    setBusy(true); setError(''); setScores([]);
    try {
      const results = await Promise.all(options.map((_, i) => api.post<{score: number}>('/decisions/predict-satisfaction', Object.fromEntries(fields.map(([k]) => [k, values[`${i}:${k}`] / 100])))));
      setScores(results.map(r => r.data.score)); setExpanded(false);
    } catch { setError('예측 기능을 사용할 수 없습니다. 기존 AI 상담 결과는 그대로 이용할 수 있습니다.'); }
    finally { setBusy(false); }
  }
  return <section className="card mt-4 sp-panel">
    <div className="sp-heading"><span className="sp-tag">ML · DL 실험</span><h3>선택 만족도 비교</h3><p>합성 데이터로 학습한 MLP의 실험적 예측입니다. 실제 만족도나 성공 확률을 보장하지 않습니다.</p></div>
    <div className="sp-toolbar"><button type="button" className="sp-secondary" aria-expanded={expanded} onClick={()=>setExpanded(v=>!v)}>{expanded?'평가 입력 접기':'평가 입력 펼치기'}</button><button type="button" className="sp-secondary" disabled={busy} onClick={defaults}>미입력 항목 50으로 채우기</button></div>
    {expanded && <><p className="sp-hint">직접 평가한 점수를 입력하세요. 50은 중립적인 임시 입력값이며 AI가 평가한 점수가 아닙니다.</p><div className="sp-grid">
      {options.map((name,i)=><fieldset key={i} className="sp-option"><legend>{i+1}. {name}</legend>{fields.map(([key,label])=>{const id=`${i}:${key}`; return <div className="sp-field" key={key}><label htmlFor={`sp-number-${i}-${key}`}>{label}</label><div className="sp-input-row"><input aria-label={`${name} ${label} 슬라이더`} type="range" min={0} max={100} step={1} disabled={busy} value={values[id]??50} onChange={e=>update(id,e.target.value)}/><input id={`sp-number-${i}-${key}`} type="number" min={0} max={100} step={1} disabled={busy} value={values[id]??''} placeholder="—" onChange={e=>update(id,e.target.value)}/></div></div>;})}</fieldset>)}
    </div></>}
    <button type="button" className="btn btn-primary sp-run" disabled={!complete||busy} onClick={()=>void run()}>{busy?'예측 중…':'선택지별 만족도 예측'}</button>
    {error && <p role="alert">{error}</p>}
    {scores.length>0 && <div className="sp-results" aria-live="polite"><h4>선택지별 예측 결과</h4>{options.map((name,i)=><div className={`sp-result ${scores[i]===best?'sp-best':''}`} key={i}><div className="sp-result-label"><span>{name} {scores[i]===best&&<small>최고 예측 점수</small>}</span><strong>{scores[i].toFixed(2)} / 5</strong></div><div className="sp-track" role="meter" aria-label={`${name} 예측 만족도`} aria-valuemin={1} aria-valuemax={5} aria-valuenow={scores[i]}><div style={{width:`${scores[i]/5*100}%`}}/></div></div>)}<p className="sp-hint">동일 점수는 공동 최고점으로 표시합니다. 최종 선택은 사용자가 결정합니다.</p></div>}
  </section>;
}
