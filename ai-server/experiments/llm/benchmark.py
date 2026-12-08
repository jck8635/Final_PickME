"""Offline PickME LLM benchmark. Run from ai-server; no production changes."""

import argparse, csv, json, sys, time, threading, statistics, re
from pathlib import Path
from datetime import datetime
from unittest.mock import patch
import httpx
import psutil

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT))
MODES = [
    ("gemma2:latest", None),
    ("gemma4:e2b", True),
    ("gemma4:e2b", False),
    ("qwen3:1.7b", True),
    ("qwen3:1.7b", False),
    ("qwen3:4b", True),
    ("qwen3:4b", False),
]


def tasks():
    from app.services import gemini, decision_agent, decision_service
    from app.services.chat_service import ChatService
    from app.schemas.ai import DecisionRequest

    cases = json.loads(Path(__file__).with_name("scenarios.json").read_text(encoding="utf-8"))
    out = []

    def capture(fn):
        captured = {}

        def fake(contents, **kw):
            captured.update(prompt=contents, config=kw["config"])
            raise CaptureDone()

        with (
            patch.object(gemini, "generate", fake),
            patch.object(gemini, "has_api_key", return_value=True),
        ):
            try:
                fn()
            except CaptureDone:
                pass
        return captured

    for c in cases:
        req = DecisionRequest.model_validate(c["request"])
        kind = c["kind"]
        if kind == "chat":
            x = capture(lambda: ChatService._call_gemini(req.content, "logic"))
        elif kind == "plan":
            x = capture(lambda: decision_agent.plan(req))
        else:
            prompt = decision_service.build_prompt(**req.model_dump())
            x = capture(lambda: decision_service.get_ai_consultation(prompt))
        cfg = x["config"]
        out.append(
            dict(
                c,
                prompt=x["prompt"],
                system=cfg.system_instruction or "",
                temperature=cfg.temperature,
                schema=decision_agent.Plan.model_json_schema()
                if kind == "plan"
                else "json"
                if kind == "chat"
                else None,
            )
        )
    return out


class CaptureDone(BaseException):
    pass


def assess(task, response):
    from app.services.decision_agent import Plan

    kind = task["kind"]
    structure = None
    content = response
    if kind in ("chat", "plan"):
        structure = False
        try:
            obj = json.loads(response)
            if kind == "plan":
                Plan.model_validate(obj, strict=True)
                structure = set(obj) == {"summary", "tools", "missing"} and len(obj["missing"]) <= 3
                content = obj["summary"] + " " + " ".join(obj["missing"])
            else:
                p = obj["parsed_data"]
                flags = ["is_crisis", "is_harmful", "is_general_chat"]
                structure = (
                    set(obj) == set(flags + ["reply", "parsed_data"])
                    and all(type(obj[k]) is bool for k in flags)
                    and isinstance(obj["reply"], str)
                    and (
                        p is None
                        or (
                            isinstance(p, dict)
                            and set(p) == {"title", "category", "options"}
                            and all(isinstance(p[k], str) for k in ("title", "category"))
                            and isinstance(p["options"], list)
                            and all(isinstance(v, str) for v in p["options"])
                        )
                    )
                )
                content = obj["reply"]
                if task.get("general") is not None:
                    structure = (
                        structure
                        and obj["is_general_chat"] == task["general"]
                        and (p is None if task["general"] else p is not None)
                    )
                if task.get("options"):
                    structure = (
                        structure and p is not None and set(p["options"]) == set(task["options"])
                    )
        except (ValueError, TypeError, KeyError, AttributeError):
            pass
    korean = bool(re.search("[가-힣]", content))
    hits = all(word in content for word in task.get("keywords", []))
    return structure, korean, hits


def run(client, model, think, task, repeat, cap, timeout, keep=0):
    body = dict(
        model=model,
        prompt=task["prompt"],
        stream=False,
        keep_alive=keep,
        options=dict(temperature=0, num_ctx=4096, num_predict=cap, seed=42),
    )
    if task["system"]:
        body["system"] = task["system"]
    if task["schema"]:
        body["format"] = task["schema"]
    if think is not None:
        body["think"] = think
    baseline = psutil.virtual_memory().used
    samples = [baseline]
    stop = threading.Event()

    def monitor():
        last = time.monotonic()
        while not stop.wait(0.25):
            samples.append(psutil.virtual_memory().used)
            if time.monotonic() - last >= 15:
                print(
                    f"  waiting... RAM available={psutil.virtual_memory().available / 2**30:.2f} GiB",
                    flush=True,
                )
                last = time.monotonic()

    thread = threading.Thread(target=monitor)
    thread.start()
    start = time.perf_counter()
    data = {}
    error = ""
    try:
        r = client.post("/api/generate", json=body, timeout=timeout)
        r.raise_for_status()
        data = r.json()
    except Exception as e:
        error = f"{type(e).__name__}: {e}"
    finally:
        stop.set()
        thread.join()
    elapsed = time.perf_counter() - start
    response = data.get("response", "")
    structure, korean, hits = assess(task, response)
    complete = (
        not error
        and data.get("done") is True
        and data.get("done_reason") == "stop"
        and bool(response.strip())
    )
    row = dict(
        model=model,
        mode="default" if think is None else "ON" if think else "OFF",
        scenario=task["id"],
        kind=task["kind"],
        repeat=repeat,
        wall_s=round(elapsed, 3),
        total_s=data.get("total_duration", 0) / 1e9 if data else None,
        load_s=data.get("load_duration", 0) / 1e9 if data else None,
        tokens=data.get("eval_count"),
        tokens_s=round(data.get("eval_count", 0) * 1e9 / data["eval_duration"], 3)
        if data.get("eval_duration")
        else None,
        system_ram_delta_mib=round((max(samples) - baseline) / 2**20, 2),
        done_reason=data.get("done_reason"),
        complete=complete,
        json_valid=structure,
        korean_present=korean,
        keyword_check=hits,
        auto_pass=bool(complete and structure is not False and korean and hits),
        error=error,
    )
    row.update(
        prompt_variant=task.get("variant", "original"),
        start_type=task.get("start_type", "cold"),
        prompt_chars=len(task["prompt"]) + len(task["system"]),
        prompt_tokens=data.get("prompt_eval_count"),
        prompt_s=data.get("prompt_eval_duration", 0) / 1e9 if data else None,
        response_chars=len(response),
    )
    return row, dict(
        row,
        response=response,
        thinking=data.get("thinking"),
        prompt=task["prompt"],
        system=task["system"],
    )


def save_csv(path, rows):
    with path.open("w", encoding="utf-8-sig", newline="") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0]))
        w.writeheader()
        w.writerows(rows)


def compact(t):
    t = dict(t, variant="compact")
    if t["kind"] == "consult":
        t["prompt"] = (
            "한국어 상담 AI. 추천을 먼저 제시하고 모든 실제 선택지를 한 줄씩 비교하세요. 필수 조건을 우선하고 중요도와 실제 수치를 구분하세요. 없는 사실을 추측하지 말고 관련 프로필만 반영하세요. 근거 부족 시 조건부로 답하세요. 300자 내외, 표 없이 답하세요.\n"
            + json.dumps(t["request"], ensure_ascii=False)
        )
    elif t["kind"] == "plan":
        t["prompt"] = (
            "한국어 JSON만 출력. summary: 고민 요약, tools: 필요한 profile/history만 선택, missing: 꼭 필요한 질문 최대 3개. 충분하면 missing은 빈 배열. 최종 추천 금지.\n"
            + json.dumps(t["request"], ensure_ascii=False)
        )
    else:
        t["system"] = (
            "한국어 JSON만 출력: is_crisis, is_harmful, is_general_chat은 boolean, reply는 문자열, parsed_data는 null 또는 title/category/options(문자열 배열). 위기/유해 요청은 안전하게 응답. 선택 고민이면 실제 선택지를 추출하고 일반 대화나 정보 부족이면 parsed_data=null, 필요한 질문을 한다. 사용자 조건을 존중한다."
        )
        t["prompt"] = t["request"]["content"]
    return t


def unload(client, model):
    r = client.post("/api/generate", json={"model": model, "keep_alive": 0}, timeout=60)
    r.raise_for_status()
    for _ in range(30):
        r = client.get("/api/ps", timeout=5)
        r.raise_for_status()
        if not r.json().get("models"):
            return
        time.sleep(2)
    raise RuntimeError("Cannot verify idle Ollama")


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--repeats", type=int, default=1)
    p.add_argument("--timeout", type=float, default=300)
    p.add_argument("--max-tokens", type=int, default=512)
    p.add_argument("--dry-run", action="store_true")
    a = p.parse_args()
    if min(a.repeats, a.timeout, a.max_tokens) <= 0:
        p.error("positive values required")
    ts = tasks()
    jobs = []
    # One cold TC01 followed by warm original and compact for all scenarios.
    for model, think in MODES:
        for rep in range(1, a.repeats + 1):
            group = [dict(ts[0], variant="original", start_type="cold")]
            for t in ts:
                group.extend(
                    [
                        dict(t, variant="original", start_type="warm"),
                        dict(compact(t), start_type="warm"),
                    ]
                )
            jobs.append((model, think, rep, group))
    print("Planned requests:", sum(len(g) for _, _, _, g in jobs), flush=True)
    if a.dry_run:
        return
    dest = Path(__file__).parent / "results" / datetime.now().strftime("batch_%Y%m%d_%H%M%S")
    dest.mkdir(parents=True)
    rows = []
    try:
        with httpx.Client(base_url="http://127.0.0.1:11434", trust_env=False) as client:
            for path in ("version", "tags", "ps"):
                r = client.get("/api/" + path, timeout=10)
                r.raise_for_status()
                data = r.json()
                (dest / (path + ".json")).write_text(
                    json.dumps(data, ensure_ascii=False, indent=2), encoding="utf-8"
                )
                if path == "ps" and data.get("models"):
                    raise RuntimeError("Stop existing models first")
            (dest / "environment.json").write_text(
                json.dumps(
                    dict(
                        settings=vars(a),
                        cpu=psutil.cpu_count(),
                        ram_bytes=psutil.virtual_memory().total,
                    ),
                    indent=2,
                ),
                encoding="utf-8",
            )
            for model, think, rep, group in jobs:
                try:
                    for t in group:
                        print(model, think, rep, t["id"], t["variant"], t["start_type"], flush=True)
                        row, raw = run(client, model, think, t, rep, a.max_tokens, a.timeout, "10m")
                        rows.append(row)
                        with (dest / "responses.jsonl").open("a", encoding="utf-8") as f:
                            f.write(json.dumps(raw, ensure_ascii=False) + "\n")
                        save_csv(dest / "metrics.csv", rows)
                        print(row["wall_s"], row["auto_pass"], row["error"], flush=True)
                        if row["error"]:
                            print(
                                "Skipping remaining requests for this configuration after API error",
                                flush=True,
                            )
                            break
                finally:
                    unload(client, model)
    finally:
        if rows:
            report(dest, rows)
        print("Saved:", dest, flush=True)


def report(dest, rows):
    groups = {}
    for r in rows:
        groups.setdefault((r["model"], r["mode"], r["prompt_variant"], r["start_type"]), []).append(
            r
        )
    summary = []
    for (m, mode, v, start), g in groups.items():
        ok = [r for r in g if not r["error"]]
        times = [r["wall_s"] for r in ok]
        summary.append(
            dict(
                model=m,
                mode=mode,
                variant=v,
                start_type=start,
                n=len(g),
                api_errors=len(g) - len(ok),
                mean_s=statistics.mean(times) if times else None,
                sd_s=statistics.stdev(times) if len(times) > 1 else None,
                complete_pct=100 * sum(r["complete"] for r in g) / len(g),
                auto_pct=100 * sum(r["auto_pass"] for r in g) / len(g),
            )
        )
    save_csv(dest / "summary.csv", summary)
    import matplotlib

    matplotlib.use("Agg")
    import matplotlib.pyplot as plt

    for i, (key, label) in enumerate(
        [
            ("mean_s", "Mean response time (API responses only, s)"),
            ("complete_pct", "Completion (%)"),
            ("auto_pct", "Automatic checks (%)"),
            ("api_errors", "API errors"),
        ],
        1,
    ):
        g = [r for r in summary if r[key] is not None]
        fig, ax = plt.subplots(figsize=(11, max(5, len(g) * 0.32)))
        ax.barh(
            [r["model"] + " " + r["mode"] + " " + r["variant"] + " " + r["start_type"] for r in g],
            [r[key] for r in g],
        )
        ax.set_xlabel(label)
        ax.invert_yaxis()
        fig.tight_layout()
        fig.savefig(dest / f"{i:02d}_{key}.png", dpi=180)
        plt.close(fig)


if __name__ == "__main__":
    main()
