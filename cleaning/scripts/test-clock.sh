#!/bin/bash
# Runs hy300-clock.sh with the projector's own shell and tools (32-bit ARM, through
# qemu) on a Linux computer. It cannot change that computer's clock: the container has no right to,
# and the projector's date command being refused is one of the checks.
#   test-clock.sh SYSTEM_TREE CLOCK_SCRIPT     (SYSTEM_TREE: the unit's extracted /system)
set -euo pipefail
SYS=$(realpath "$1"); SCRIPT=$(realpath "$2")
T=$(mktemp -d -p "${TMPDIR:-/tmp}"); trap 'rm -rf "$T"' EXIT
mkdir -p "$T"/root/{system,apex/com.android.runtime,t,dev,proc,sys,etc,run,tmp} "$T/t/bin"
cp "$SCRIPT" "$T/t/clock.sh"
# A pretended clock, for everything except the last check.
cat > "$T/t/bin/date" <<'D'
#!/system/bin/sh
case $1 in
    +%s) cat /t/now ;;
    -u) echo "${2#@}" > /t/now; echo x >> /t/moves ;;
esac
D
chmod +x "$T/t/bin/date"
cat > "$T/t/test.sh" <<'D'
#!/system/bin/sh
F=1798182000; n=0; X=/t/d/last
eq() { if [ "$1" != "$2" ]; then echo "FAIL $3: want '$1', got '$2'"; exit 1; fi; n=$((n + 1)); }
c() { PATH=/t/bin:/system/bin /system/bin/sh /t/clock.sh "$1" $F /t/d 2>/dev/null; }
start() { echo "$1" > /t/now; rm -f /t/moves; c set; cat /t/now; }
mkdir /t/d
eq $F "$(start 1704067260)" "first start, nothing saved: the build date"
eq 1798190000 "$(start 1798190000)" "a clock that is ahead is left alone"
[ -e /t/moves ] && { echo "FAIL moved a good clock"; exit 1; }
echo 1798200000 > /t/now; c note; eq 1798200000 "$(cat $X)" "saved"
echo 1798203599 > /t/now; c note; eq 1798200000 "$(cat $X)" "not again within the hour"
echo 1798203600 > /t/now; c note; eq 1798203600 "$(cat $X)" "again after an hour"
eq 1798203600 "$(start 1704067260)" "unplugged: back to the last good time"
echo 1808203600 > /t/now; c note; eq 1808203600 "$(cat $X)" "the internet moved it four months on: saved at once"
eq 1808203600 "$(start 1704067260)" "and used at the next start"
echo 1899999999 > /t/now; c note; echo 1808300000 > /t/now; c note
eq 1808300000 "$(cat $X)" "a clock set wrongly ahead is corrected in the file too"
echo 1704067300 > /t/now; c note; eq 1808300000 "$(cat $X)" "a clock from 2024 is never saved"
eq 0 "$(ls /t/d | grep -c new)" "nothing left behind"
for bad in "" abc 1704067260 99999999999 2999999999 4294967295 -5 "1808300000 x" 1808300000000 '$(reboot)'; do
    echo "$bad" > $X; eq $F "$(start 1704067260)" "damaged file: $bad"
done
printf '\0\0\0\0' > $X; eq $F "$(start 1704067260)" "zeros after a power cut"
rm $X; mkdir $X; eq $F "$(start 1704067260)" "not a file"; rmdir $X
echo 1808300000 > $X; eq 1808300000 "$(start 0)" "clock at 1970"
rm -r /t/d; eq $F "$(start 1704067260)" "no folder"
mkdir /t/d; echo 1808300000 > /t/now
PATH=/t/bin:/system/bin /system/bin/sh /t/clock.sh keep $F /t/d & sleep 3
eq 1808300000 "$(cat $X)" "the running service saves"; kill $!
eq "2027-04-21 00:53:20" "$(TZ=UTC date -u -d @1808268800 '+%Y-%m-%d %H:%M:%S')" "the projector's own date reads @seconds"
echo "clock: $n checks passed"
D
# seccomp is off because this Android stops when its personality call is refused.
P=(timeout 90 podman run --rm --network none --security-opt seccomp=unconfined -e PATH=/system/bin -v "$SYS:/system:ro" -v "$SYS/apex/com.android.runtime:/apex/com.android.runtime:ro" -v "$T/t:/t")
"${P[@]}" --rootfs "$T/root" /system/bin/sh /t/test.sh
# The real date command, asked to move a clock that is behind the wanted time.
"${P[@]}" -e QEMU_STRACE=1 --rootfs "$T/root" /system/bin/sh -c 'mkdir /t/e; exec /system/bin/sh /t/clock.sh set 1999999999 /t/e' > "$T/trace" 2>&1 || true
grep -aE 'settimeofday|clock_settime' "$T/trace" | tee "$T/set"
grep -q 1999999999 "$T/set" && grep -qi "not permitted" "$T/set" && echo "clock: the projector's date command asks the kernel for exactly that time"
