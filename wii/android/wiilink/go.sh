H=$(dumpsys bluetooth_manager 2>/dev/null | grep -m1 -iE '^ *address' | grep -oE '([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}')
logcat -c; am force-stop ca.grandroid.wiitest; nohup logcat -s WiiTest bt_btif:W BluetoothHidHostService:V BluetoothHidHostServiceJni:V bt_btm_sec:V hid-wiimote:V >/data/local/tmp/wiilog.txt 2>&1 </dev/null &
am start -n ca.grandroid.wiilink/.Main --es host "$H" >/dev/null
