#!/bin/zsh
a=~/Library/Android/sdk/platform-tools/adb; P=com.android.tv.settings/.device.displaysound.aw_displaysound.PictureSettingsActivity
perl -e 'alarm 25; exec @ARGV' $a -s $1:5555 shell "am start -n $P >/dev/null; sleep 1.8; for n in 1 2; do uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; tr '>' '\n' < /data/local/tmp/u.xml | grep -E 'text=\"[^\"]+\"|focused=\"true\"' | sed -E 's/.* text=\"([^\"]*)\".* focused=\"([a-z]*)\".*/\1 \2/' | tr '\n' '|'; echo; [ \$n = 1 ] && input keyevent 20 20 20 20 20 20; sleep 0.8; done; input keyevent 4; sleep 0.5"
