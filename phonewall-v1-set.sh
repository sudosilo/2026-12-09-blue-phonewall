#!/data/data/com.termux/files/usr/bin/bash
read -p "Which phone is this, orange blue or green: " COLOR
COLOR=$(echo "$COLOR" | tr 'A-Z' 'a-z' | tr -d ' ')
pkg install -y curl termux-api
cd ~
curl -L -o "phonewall-v1-$COLOR.png" "https://raw.githubusercontent.com/sudosilo/2026-12-09-blue-phonewall/main/phonewall-v1-$COLOR.png"
termux-wallpaper -f "$HOME/phonewall-v1-$COLOR.png"
termux-wallpaper -l -f "$HOME/phonewall-v1-$COLOR.png"
echo "Wallpaper set for $COLOR"
