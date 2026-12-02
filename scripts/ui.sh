#!/bin/bash
# -----------------------------------------------------------------------------
# ui.sh - Pequeño ayudante para manejar la app en un emulador desde la terminal
# (se usó para rellenar datos de prueba y sacar las capturas del README).
#
# Requisitos: emulador arrancado y adb accesible.
#   - Usa $ANDROID_HOME (o $ANDROID_SDK_ROOT) si existe; si no, el SDK por
#     defecto de Android Studio en Windows (%LOCALAPPDATA%\Android\Sdk).
#
# Uso:
#   scripts/ui.sh texts                 -> lista los textos visibles en pantalla
#   scripts/ui.sh tap "Guardar"         -> pulsa el primer elemento cuyo texto
#                                          contiene "Guardar" (o su contentDescription)
#   scripts/ui.sh type "Compra semanal" -> escribe en el campo con foco (solo ASCII)
#   scripts/ui.sh back                  -> botón Atrás (también oculta el teclado)
#   scripts/ui.sh shot captura.png      -> guarda una captura de pantalla
#
# Cómo funciona: "uiautomator dump" vuelca el árbol de vistas a un XML;
# se busca el nodo por su texto, se calcula el centro de sus "bounds"
# y se pulsa con "input tap".
# -----------------------------------------------------------------------------
export MSYS_NO_PATHCONV=1   # Git Bash en Windows: no convertir /sdcard en C:/...

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$LOCALAPPDATA/Android/Sdk}}"
ADB="$SDK/platform-tools/adb"
[ -x "$ADB" ] || [ -x "$ADB.exe" ] || ADB=adb

dump() {
  "$ADB" shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  "$ADB" exec-out cat /sdcard/ui.xml
}

case "$1" in
  tap)
    xml=$(dump)
    b=$(echo "$xml" | tr '>' '\n' | grep -E "text=\"[^\"]*$2" | head -1 \
        | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"')
    [ -z "$b" ] && b=$(echo "$xml" | tr '>' '\n' | grep -F "content-desc=\"$2\"" | head -1 \
        | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"')
    [ -z "$b" ] && { echo "NOT FOUND: $2"; exit 1; }
    read -r x1 y1 x2 y2 <<<"$(echo "$b" | grep -oE '[0-9]+' | tr '\n' ' ')"
    "$ADB" shell input tap $(( (x1 + x2) / 2 )) $(( (y1 + y2) / 2 ))
    sleep 1 ;;
  type)
    "$ADB" shell input text "$(echo "$2" | sed 's/ /%s/g')"
    sleep 0.5 ;;
  back)
    "$ADB" shell input keyevent 4
    sleep 1 ;;
  shot)
    "$ADB" exec-out screencap -p > "$2" ;;
  texts)
    dump | tr '>' '\n' | grep -oE '(text|content-desc)="[^"]+"' ;;
  *)
    echo "Uso: $0 {texts|tap TEXTO|type TEXTO|back|shot FICHERO}"; exit 1 ;;
esac
