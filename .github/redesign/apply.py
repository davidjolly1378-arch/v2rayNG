#!/usr/bin/env python3
"""
V2Zaki redesign step (run by the "Redesign Workflow").

Idempotent: safe to run many times. It
  * deletes the old multi-screen UI (activities, view models, TV UI, shortcuts, widget, tests of those),
  * removes every non-English translation,
  * rebrands the app (name, notification text) and keeps the Xray core selection unchanged.

The new single screen (MainActivity, ZakiScreen, ZakiViewModel, Theme) is shipped as files in the ZIP.
"""
import pathlib
import re
import shutil
import sys

ROOT = pathlib.Path(__file__).resolve().parents[2]
APP = ROOT / "V2rayNG" / "app" / "src"
JAVA = APP / "main" / "java" / "com" / "v2ray" / "ang"
RES = APP / "main" / "res"
TEST = APP / "test" / "java" / "com" / "v2ray" / "ang"

DELETE_MAIN = [
    "helper/QRCodeScannerHelper.kt",
    "receiver/TaskerReceiver.kt",
    "receiver/WidgetProvider.kt",
    "ui/TranslatorsActivity.kt",
    "ui/UrlSchemeActivity.kt",
    "ui/mobile/AboutActivity.kt",
    "ui/mobile/AppPickerActivity.kt",
    "ui/mobile/AppSelection.kt",
    "ui/mobile/BackupActivity.kt",
    "ui/mobile/CheckUpdateActivity.kt",
    "ui/mobile/LogcatActivity.kt",
    "ui/mobile/PerAppProxyActivity.kt",
    "ui/mobile/RoutingEditActivity.kt",
    "ui/mobile/RoutingSettingActivity.kt",
    "ui/mobile/ScannerActivity.kt",
    "ui/mobile/SettingsActivity.kt",
    "ui/mobile/SubEditActivity.kt",
    "ui/mobile/SubSettingActivity.kt",
    "ui/mobile/UserAssetActivity.kt",
    "ui/mobile/UserAssetUrlActivity.kt",
    "ui/mobile/base/HelperBaseComponentActivity.kt",
    "ui/mobile/compose/Components.kt",
    "ui/mobile/compose/Dialog.kt",
    "ui/mobile/compose/EditorFocus.kt",
    "ui/mobile/compose/FormFields.kt",
    "ui/mobile/compose/Menu.kt",
    "ui/mobile/compose/Scrollbar.kt",
    "ui/mobile/compose/ServerSelectListDialog.kt",
    "ui/mobile/compose/SettingsItem.kt",
    "ui/mobile/compose/SubscriptionUpdateDialog.kt",
    "ui/mobile/main/MainContract.kt",
    "ui/mobile/main/component/MainBottomBar.kt",
    "ui/mobile/main/component/MainDialogs.kt",
    "ui/mobile/main/component/MainDrawer.kt",
    "ui/mobile/main/component/MainGroupTab.kt",
    "ui/mobile/main/component/MainImportMenu.kt",
    "ui/mobile/main/component/MainScreen.kt",
    "ui/mobile/main/component/MainServerPager.kt",
    "ui/mobile/main/component/MainTopBar.kt",
    "ui/mobile/server/BaseServerActivity.kt",
    "ui/mobile/server/ProfileEditorResult.kt",
    "ui/mobile/server/ProxyChainMembers.kt",
    "ui/mobile/server/ServerCustomConfigActivity.kt",
    "ui/mobile/server/ServerGroupActivity.kt",
    "ui/mobile/server/ServerHttpActivity.kt",
    "ui/mobile/server/ServerHysteria2Activity.kt",
    "ui/mobile/server/ServerMasqueActivity.kt",
    "ui/mobile/server/ServerProxyChainActivity.kt",
    "ui/mobile/server/ServerShadowsocksActivity.kt",
    "ui/mobile/server/ServerSocksActivity.kt",
    "ui/mobile/server/ServerTrojanActivity.kt",
    "ui/mobile/server/ServerUiState.kt",
    "ui/mobile/server/ServerVlessActivity.kt",
    "ui/mobile/server/ServerVmessActivity.kt",
    "ui/mobile/server/ServerWireguardActivity.kt",
    "ui/shortcut/ScScannerActivity.kt",
    "ui/shortcut/ScStartActivity.kt",
    "ui/shortcut/ScStopActivity.kt",
    "ui/shortcut/ScSwitchActivity.kt",
    "ui/shortcut/TaskerActivity.kt",
    "ui/tv/compose/DpadFocus.kt",
    "ui/tv/compose/DpadReorder.kt",
    "ui/tv/compose/TvControls.kt",
    "ui/tv/compose/TvMainDialogs.kt",
    "ui/tv/compose/TvReorderableItem.kt",
    "ui/tv/compose/TvTextField.kt",
    "ui/tv/main/TvGroupTab.kt",
    "ui/tv/main/TvMainActivity.kt",
    "ui/tv/main/TvMainDialogs.kt",
    "ui/tv/main/TvMainDrawer.kt",
    "ui/tv/main/TvMainProfiles.kt",
    "ui/tv/main/TvMainScreen.kt",
    "ui/tv/main/TvMainStatusBar.kt",
    "ui/tv/main/TvMainTopBar.kt",
    "ui/tv/main/TvProfileGroup.kt",
    "vm/AboutViewModel.kt",
    "vm/AppPickerViewModel.kt",
    "vm/BackupViewModel.kt",
    "vm/CheckUpdateViewModel.kt",
    "vm/LogcatViewModel.kt",
    "vm/MainViewModel.kt",
    "vm/PerAppProxyViewModel.kt",
    "vm/RoutingEditViewModel.kt",
    "vm/RoutingSettingsViewModel.kt",
    "vm/ScannerViewModel.kt",
    "vm/ServerViewModel.kt",
    "vm/SettingsViewModel.kt",
    "vm/SubEditViewModel.kt",
    "vm/SubscriptionUpdateViewModel.kt",
    "vm/SubscriptionsViewModel.kt",
    "vm/TaskerViewModel.kt",
    "vm/UrlSchemeViewModel.kt",
    "vm/UserAssetUrlViewModel.kt",
    "vm/UserAssetViewModel.kt"
]

DELETE_TESTS = [
    "core/CoreOutboundBuilderXdriveTest.kt",
    "handler/OrphanProfileCleanerTest.kt",
    "service/DialerWebviewServiceTest.kt",
    "ui/ScannerActivityTest.kt",
    "ui/apppicker/AppPickerViewModelTest.kt",
    "ui/compose/FormFieldsTest.kt",
    "ui/logcat/LogcatEntryTest.kt",
    "ui/main/MainImportMenuTest.kt",
    "ui/main/MainTestRequestsTest.kt",
    "ui/main/ServerDeleteTargetTest.kt",
    "ui/main/ServerGroupUiStateTest.kt",
    "ui/server/ProxyChainMembersTest.kt",
    "ui/settings/SettingsViewModelTest.kt",
    "ui/tv/main/TvMainInteractionTest.kt",
    "ui/userasset/UserAssetViewModelTest.kt"
]

LOCALE_DIRS = ["values-ar", "values-az", "values-bn", "values-bqi-rIR", "values-fa",
               "values-ru", "values-vi", "values-zh-rCN", "values-zh-rTW"]

errors = []


def remove(path: pathlib.Path):
    if path.is_dir():
        shutil.rmtree(path)
        print("deleted dir ", path.relative_to(ROOT))
    elif path.exists():
        path.unlink()
        print("deleted file", path.relative_to(ROOT))


NEW_FILES = ("ui/mobile/main/MainActivity.kt", "ui/mobile/main/ZakiScreen.kt", "vm/ZakiViewModel.kt",
             "ui/mobile/compose/Theme.kt")


def check_new_files(stage):
    for needed in NEW_FILES:
        if not (JAVA / needed).exists():
            errors.append("missing new file (%s): %s  (upload the V2Zaki ZIP first)" % (stage, needed))
    if errors:
        print("\n".join("ERROR: " + e for e in errors))
        sys.exit(1)


# 0) the new files must be present (they come with the ZIP)
check_new_files("before cleanup")
assert "ZakiScreen" in (JAVA / "ui/mobile/main/MainActivity.kt").read_text(encoding="utf-8"), \
    "MainActivity.kt is still the old one - upload the V2Zaki ZIP first"

# 1) old UI
for rel in DELETE_MAIN:
    remove(JAVA / rel)
for rel in DELETE_TESTS:
    remove(TEST / rel)

# remove now-empty directories under ui/ and vm/
for base in (JAVA / "ui", JAVA / "vm", TEST / "ui"):
    if base.exists():
        for d in sorted((p for p in base.rglob("*") if p.is_dir()), key=lambda p: len(p.parts), reverse=True):
            if not any(d.iterdir()):
                d.rmdir()

# 2) English only
for name in LOCALE_DIRS:
    remove(RES / name)

# 3) branding
strings = RES / "values" / "strings.xml"
text = strings.read_text(encoding="utf-8")
new = text.replace("v2rayNG", "V2Zaki")
if new != text:
    strings.write_text(new, encoding="utf-8")
    print("rebranded values/strings.xml")

# 3b) one unified name everywhere (quick-settings tile label)
src_strings = strings.read_text(encoding="utf-8")
tile_old = '<string name="app_tile_name">Switch</string>'
if tile_old in src_strings:
    strings.write_text(src_strings.replace(tile_old, '<string name="app_tile_name" translatable="false">V2Zaki</string>'),
                       encoding="utf-8")
    print("renamed quick tile to V2Zaki")

# 4) keep the Xray core code path identical after the application id change
utils = JAVA / "util" / "Utils.kt"
src = utils.read_text(encoding="utf-8")
old = 'fun isXray(): Boolean = BuildConfig.APPLICATION_ID.startsWith("com.v2ray.ang")'
if old in src:
    utils.write_text(src.replace(old, "fun isXray(): Boolean = true"), encoding="utf-8")
    print("patched Utils.isXray()")
elif "fun isXray(): Boolean = true" not in src:
    errors.append("Utils.isXray() was not found in the expected form")

# 5) sanity checks
check_new_files("after cleanup")
manifest = (APP / "main" / "AndroidManifest.xml").read_text(encoding="utf-8")
if len(re.findall(r"<activity\b", manifest)) != 1:
    errors.append("AndroidManifest.xml should contain exactly one <activity>")
for f in JAVA.rglob("*.kt"):
    t = f.read_text(encoding="utf-8")
    if "ui.tv" in t or "import com.v2ray.ang.ui.mobile.main.component" in t or "MainViewModel" in t:
        errors.append("stale reference in " + str(f.relative_to(ROOT)))

if errors:
    print("\n".join("ERROR: " + e for e in errors))
    sys.exit(1)
print("V2Zaki redesign applied.")
