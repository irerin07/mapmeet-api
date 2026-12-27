"""PostToolUse(Bash|PowerShell): gh pr create가 PR을 만들면 그 PR에 Auto-fix를 켜라고 Claude에게 알린다.

훅은 앱 기능(mcp__ccd_pr__set_monitor)을 직접 부를 수 없어서, 다음 행동을 지시하는 문맥만 넣는다.
Auto-fix로 고친 커밋의 push는 confirm_push.py가 승인을 받게 한다.
"""
import json
import re
import sys

sys.stdin.reconfigure(encoding="utf-8")
sys.stdout.reconfigure(encoding="utf-8")

PR_URL = re.compile(r"https://github\.com/[\w.-]+/[\w.-]+/pull/\d+")


def output_text(response):
    if isinstance(response, str):
        return response
    if isinstance(response, dict):
        return "\n".join(str(response.get(key) or "") for key in ("stdout", "output", "result"))
    return ""


def main():
    data = json.load(sys.stdin)
    command = (data.get("tool_input") or {}).get("command") or ""
    if "gh pr create" not in command:
        return

    url = PR_URL.search(output_text(data.get("tool_response")))
    if not url:
        return

    print(json.dumps({
        "hookSpecificOutput": {
            "hookEventName": "PostToolUse",
            "additionalContext": f"PR {url.group(0)}을(를) 만들었다. 프로젝트 규칙(CLAUDE.md Git 절)에 따라 바로 "
                                 "mcp__ccd_pr__get_status로 연결을 확인하고 mcp__ccd_pr__set_monitor로 이 PR에 "
                                 "Auto-fix(auto_fix, address_comments)를 켠다. 켤 수 없으면 이유를 사용자에게 알린다.",
        }
    }, ensure_ascii=False))


if __name__ == "__main__":
    main()
