#!/bin/sh
set -eu

export DISPLAY="${DISPLAY:-:99}"

Xvfb "$DISPLAY" -screen 0 "${SCREEN_GEOMETRY:-1280x800x24}" -ac -nolisten tcp &
xvfb_pid=$!
vnc_pid=
websockify_pid=
app_pid=

cleanup() {
    for pid in "$app_pid" "$websockify_pid" "$vnc_pid" "$xvfb_pid"; do
        if [ -n "$pid" ]; then
            kill "$pid" 2>/dev/null || true
        fi
    done
}
stop() {
    cleanup
    exit 0
}
trap cleanup EXIT
trap stop INT TERM

socket_path="/tmp/.X11-unix/X${DISPLAY#*:}"
attempt=0
while [ ! -S "$socket_path" ] && [ "$attempt" -lt 50 ]; do
    kill -0 "$xvfb_pid" 2>/dev/null || {
        echo "Virtual display failed to start." >&2
        exit 1
    }
    sleep 0.1
    attempt=$((attempt + 1))
done
if [ ! -S "$socket_path" ]; then
    echo "Timed out waiting for the virtual display." >&2
    exit 1
fi

x11vnc -display "$DISPLAY" -forever -shared -nopw -listen 127.0.0.1 -rfbport 5900 &
vnc_pid=$!
websockify --web=/usr/share/novnc/ 0.0.0.0:6080 127.0.0.1:5900 &
websockify_pid=$!

mvn -q javafx:run &
app_pid=$!
wait "$app_pid"
