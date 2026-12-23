P=com.somendraadithya.universevault
shot(){ adb exec-out screencap -p > out/$1.png; }
notes(){ echo "== $1 $(adb shell date)"; adb shell dumpsys notification --noredact | grep -E "NotificationRecord.*$P|android.title=" | grep -A1 $P | cut -c1-150; }
alarms(){ adb shell dumpsys alarm | grep -A3 "RTC_WAKEUP.*$P" | cut -c1-170; }
tap(){ for n in 1 2 3 4 5; do adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml out/u.xml >/dev/null; python3 - "$1" <<'PY' && return; sleep 4; done; }
import re,sys,subprocess
x=open('out/u.xml',encoding='utf8').read()
m=re.search(r'<node[^>]*text="'+sys.argv[1]+r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
print('tap',sys.argv[1],bool(m))
if not m: sys.exit(1)
a,b,c,d=map(int,m.groups()); subprocess.run(['adb','shell','input','tap',str((a+c)//2),str((b+d)//2)])
PY
{
adb root; sleep 3; adb wait-for-device
adb shell getprop ro.build.version.release
adb shell settings put global auto_time 0
adb shell settings put global hide_error_dialogs 1; sleep 40
adb shell date 122310002026.00
adb install /tmp/universal.apk
adb shell am start -n $P/.MainActivity; sleep 45
shot 0_start
adb shell input tap 540 1204; sleep 5; adb shell input text Test; sleep 8; shot 1_onboard
tap "Open my vault ✦"; sleep 8
tap "Allow"; sleep 8; shot 2_home; notes first; alarms
tap "Vault"; sleep 5; shot 3_vault
adb shell input keyevent 4; sleep 4; shot 4_back
adb shell dumpsys activity activities | grep -m1 ResumedActivity
adb shell input keyevent 4; sleep 3; adb shell dumpsys activity activities | grep -m1 ResumedActivity
adb shell kill -9 $(adb shell pidof $P); sleep 2; echo "process: [$(adb shell pidof $P)]"
for h in 1106 1212; do adb shell date 1223${h}2026.00; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null; sleep 12; notes $h; done
alarms
adb shell cmd statusbar expand-notifications; sleep 4; shot 5_shade; adb shell cmd statusbar collapse
adb shell am start -n $P/.MainActivity; sleep 25; shot 6_open
adb logcat -d | grep -E "FATAL EXCEPTION|E AndroidRuntime" | head
} > out/log.txt 2>&1
true
