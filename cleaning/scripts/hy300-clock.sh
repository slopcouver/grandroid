#!/system/bin/sh
# HY300 clean image: a sensible date before there is internet.
#
# Unplugged, the projector forgets the date and starts in January 2024. Every
# website certificate is newer than that, so a hotel's secure (https) login page
# would be refused, and without that login the internet cannot correct the clock.
#
#   set  FLOOR   once at start, before Android: move a clock that is too old
#                forward to the last good time, and never to less than FLOOR
#   keep FLOOR   while running: write the time down, about once an hour
#
# FLOOR is the day this image was made, in seconds since 1970 (UTC). Only a clock
# that is behind is moved. The internet still sets the exact time.
FLOOR=$2
DIR=${3:-/data/misc/hy300-clock}   # another folder only in the test

# A time to trust: ten digits, not before FLOOR, and before 2036. This shell and
# this Android count in 32 bits, which end in 2038.
good() {
    case $1 in
        1[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]) ;;
        20[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]) ;;
        *) return 1 ;;
    esac
    [ "$1" -ge "$FLOOR" ]
}

load() {
    saved=
    [ -r "$DIR/last" ] && read -r saved < "$DIR/last"
    good "$saved" || saved=
}

# One look at the clock. Written when an hour has passed, and at once when the
# internet has moved the clock. The new file is on the chip before it replaces
# the old one, because people switch this projector off by pulling the plug.
note() {
    now=$(date +%s)
    good "$now" || return 0
    load
    if [ -z "$saved" ] || [ "$now" -lt "$saved" ] || [ $((now - saved)) -ge 3600 ]; then
        echo "$now" > "$DIR/new" && fsync "$DIR/new" && mv -f "$DIR/new" "$DIR/last" &&
            log -t hy300-clock "saved $now"
    fi
}

case $1 in
    set)
        load
        want=${saved:-$FLOOR}
        now=$(date +%s)
        if [ "$now" -lt "$want" ]; then
            date -u "@$want" > /dev/null
            log -t hy300-clock "started at $now, moved to $want (saved: ${saved:-none})"
        else
            log -t hy300-clock "started at $now, left alone (saved: ${saved:-none})"
        fi
        ;;
    note) note ;;
    keep) while :; do note; sleep 60; done ;;
esac
