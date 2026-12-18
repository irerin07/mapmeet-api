# Git Flow 공통 규칙 (pre-commit, pre-merge-commit이 불러 쓴다)

PROTECTED_BRANCHES="main develop"
BRANCH_PATTERN='^(feature/[a-z0-9]+(-[a-z0-9]+)*|release/[0-9]+\.[0-9]+\.[0-9]+|hotfix/[0-9]+\.[0-9]+\.[0-9]+)$'

current_branch() {
	git symbolic-ref --quiet --short HEAD 2>/dev/null
}

is_protected() {
	for protected in $PROTECTED_BRANCHES; do
		[ "$1" = "$protected" ] && return 0
	done
	return 1
}
