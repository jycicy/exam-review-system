#!/usr/bin/env bash
set -euo pipefail
BASE="${BASE:-http://127.0.0.1:43121}"
USER_NAME="demo_$(date +%s)"
python3 - "$BASE" "$USER_NAME" << 'PY'
import json, sys, urllib.request, pathlib
base, username = sys.argv[1], sys.argv[2]

def call(method, path, payload=None, token=None, form=None):
    data = None
    headers = {}
    if payload is not None:
        data = json.dumps(payload).encode()
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(base + path, data=data, headers=headers, method=method)
    if token:
        req.add_header("Authorization", "Bearer " + token)
    if form is not None:
        req = urllib.request.Request(base + path, data=form, method=method)
        if token:
            req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req) as res:
        body = json.loads(res.read().decode())
    if body.get("code") not in (0, None) and "code" in body and body["code"] != 0:
        raise SystemExit(f"{path} failed: {body}")
    return body["data"]

reg = call("POST", "/api/auth/register", {"username": username, "password": "pass1234", "timezone": "Asia/Shanghai"})
token = reg["accessToken"]
created = call("POST", "/api/questions", {
    "sceneId": "2",
    "questionType": "SINGLE",
    "stem": "【演示数据·自拟】The report was finished yesterday.",
    "options": [{"key": "A", "text": "finish"}, {"key": "B", "text": "finished"}],
    "standardAnswer": "B",
    "userAnalysis": "自拟例句。",
    "demoMark": True
}, token)
qid = created["id"]
version = created["version"]
confirmed = call("POST", f"/api/questions/{qid}/confirm", {"version": version}, token)
tagged = call("PUT", f"/api/questions/{qid}/knowledge", {"version": confirmed["version"], "knowledgePointIds": ["201"]}, token)
plan = call("POST", "/api/review/plans", {"questionIds": [qid]}, token)
schedule = plan[0]
attempt = call("POST", "/api/review/submit", {
    "scheduleId": schedule["id"], "version": schedule["version"], "idempotencyKey": "demo-flow-0001",
    "mode": "OBJECTIVE", "answer": "B", "selfRating": "GOOD"
}, token)
replay = call("POST", "/api/review/submit", {
    "scheduleId": schedule["id"], "version": schedule["version"], "idempotencyKey": "demo-flow-0001",
    "mode": "OBJECTIVE", "answer": "B", "selfRating": "GOOD"
}, token)
stats = call("GET", "/api/stats/overview", token=token)
status = call("GET", "/api/system/status")
print(json.dumps({
    "user": username,
    "questionId": qid,
    "attemptId": attempt["id"],
    "replay": replay["replay"],
    "dueOn": attempt["dueOn"],
    "intervalDays": attempt["intervalDays"],
    "objectiveCorrect": stats["objectiveCorrect"],
    "questionStatus": tagged["status"],
    "ai": status
}, ensure_ascii=False, indent=2))
pathlib.Path("/tmp/demo-flow-result.json").write_text(json.dumps({"token": token, "user": username}, ensure_ascii=False))
PY
echo "demo flow ok for $USER_NAME"
