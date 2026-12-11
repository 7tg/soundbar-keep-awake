#!/bin/bash
# Start a headless emulator: ./emu.sh tv | phone   (stop with: adb -s <serial> emu kill)
case "$1" in
  tv)    AVD=tv36;    PORT=5560 ;;
  phone) AVD=phone36; PORT=5562 ;;
  *) echo "usage: $0 tv|phone"; exit 1 ;;
esac
exec "$HOME/Android/Sdk/emulator/emulator" -avd "$AVD" -no-window -no-audio -no-boot-anim \
  -gpu swiftshader_indirect -no-snapshot -port "$PORT"
