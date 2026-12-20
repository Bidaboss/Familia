#!/usr/bin/env bash
# Workflow « Mise à jour silencieuse » : sur l'émulateur déjà démarré, installe la version 1000,
# puis fait installer la 1001 par l'appli elle-même (silent = true). Réussit seulement si la 1001
# est installée sans aucune question d'Android. Usage : verifier-mise-a-jour-silencieuse.sh <api>
set -euo pipefail
api="$1"
P=fr.familia.app.test

adb install -r apks/v1000.apk
adb shell dumpsys package "$P" | grep -m1 versionCode
# Like a member who allowed « Installer des applis inconnues » once for Familia.
adb shell appops set "$P" REQUEST_INSTALL_PACKAGES allow

# The APK the app would have downloaded and checked, in its own cache.
adb shell run-as "$P" mkdir -p cache/updates
adb exec-in "run-as $P sh -c 'cat > cache/updates/familia-1001.apk'" < apks/v1001.apk
adb shell run-as "$P" ls -l cache/updates

adb logcat -c
adb shell am broadcast -f 32 -n "$P/fr.familia.app.feature.update.SilentUpdateProbeReceiver" --es versionCode 1001

ok=0
for _ in $(seq 1 45); do
  if adb shell dumpsys package "$P" | grep -q "versionCode=1001"; then ok=1; break; fi
  sleep 2
done

adb shell dumpsys package "$P" | grep -m1 versionCode || true
adb logcat -d | grep -iE "PackageInstaller|SilentUpdateProbe|InstallResult" | tail -n 40 || true

if [ "$ok" = 1 ]; then
  echo "- API $api : mise à jour installée seule, sans question" >> "$GITHUB_STEP_SUMMARY"
else
  adb shell run-as "$P" cat shared_prefs/familia.xml || true
  echo "::error::API $api : la version 1001 ne s'est pas installée seule"
  exit 1
fi
