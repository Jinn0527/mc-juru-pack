#!/bin/bash
# Stop 훅: 마지막 답변에 한글이 하나도 없으면 멈추지 못하게 하고 한국어로 다시 쓰게 한다.
# jq 없이 bash/grep/sed 만 써서 윈도우 Git Bash 에서도 돈다.
input=$(cat)
# 이미 이 훅 때문에 다시 쓰는 중이면 그냥 끝낸다 (무한 반복 방지)
echo "$input" | grep -q '"stop_hook_active" *: *true' && exit 0
path=$(echo "$input" | grep -o '"transcript_path" *: *"[^"]*"' | sed 's/.*: *"//; s/"$//; s/\\\\/\\/g')
[ -f "$path" ] || exit 0
last=$(grep '"role":"assistant"' "$path" | grep '"type":"text"' | tail -n 1)
[ -n "$last" ] || exit 0
text=$(echo "$last" | grep -o '"text":"\([^"\\]\|\\.\)*"')
# 한글 음절은 UTF-8 에서 0xEA~0xED 로 시작한다
echo "$text" | LC_ALL=C grep -q $'[\xea-\xed]' && exit 0
# 영어 글자가 거의 없으면(코드·숫자만) 넘어간다
[ "$(echo "$text" | LC_ALL=C grep -o '[A-Za-z]' | wc -l)" -lt 40 ] && exit 0
echo '{"decision":"block","reason":"마지막 답변이 한국어가 아니다. 같은 내용을 한국어로 다시 써서 사용자에게 답한다."}'
exit 0
