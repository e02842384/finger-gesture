import subprocess, time, os, re, sys
import xml.etree.ElementTree as ET

OUT = "captures"; os.makedirs(OUT, exist_ok=True)
REPORT = open(f"{OUT}/report.txt", "w", encoding="utf-8")
def log(*a):
    s = " ".join(str(x) for x in a); REPORT.write(s + "\n"); REPORT.flush(); print(s, flush=True)

def adb(*a, t=120): return subprocess.run(["adb", *a], capture_output=True, timeout=t)
def sh(cmd): return adb("shell", cmd).stdout.decode("utf-8", "ignore")

def shot(name):
    r = subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60)
    open(f"{OUT}/{name}.png", "wb").write(r.stdout); log("shot", name, len(r.stdout))

def dump(name=None):
    adb("shell", "uiautomator", "dump", "/sdcard/d.xml")
    x = adb("exec-out", "cat", "/sdcard/d.xml").stdout.decode("utf-8", "ignore")
    if name: open(f"{OUT}/{name}.xml", "w", encoding="utf-8").write(x)
    return x

def nodes(x):
    out = []
    try:
        for n in ET.fromstring(x).iter("node"):
            m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
            if m: out.append((n.get("text", ""), n.get("class", ""), tuple(map(int, m.groups()))))
    except Exception as e: log("xml parse fail", e)
    return out

def find(text, idx=0, exact=False, cls=None, xml=None):
    ns = nodes(xml or dump()); hits = [n for n in ns if (n[0] == text if exact else text in n[0]) and (cls is None or n[1] == cls)]
    return hits[idx] if len(hits) > idx else None

def tap_xy(x, y): adb("shell", "input", "tap", str(int(x)), str(int(y)))
def tap_text(text, idx=0, exact=False, cls=None, wait=1.3):
    n = find(text, idx, exact, cls)
    if not n: log("MISSING", text); return False
    l, t, r, b = n[2]; tap_xy((l + r) / 2, (t + b) / 2); log("tap", text, (l + r) // 2, (t + b) // 2); time.sleep(wait); return True
def swipe(x1, y1, x2, y2, ms=500): adb("shell", "input", "swipe", str(x1), str(y1), str(x2), str(y2), str(ms))
def typ(s): adb("shell", "input", "text", s); time.sleep(.5)

def ensure_service():
    if "GestureAccessibilityService" in sh("dumpsys accessibility | grep -i 'Bound services'"): return
    sh("settings put secure enabled_accessibility_services ''"); time.sleep(1)
    sh("settings put secure enabled_accessibility_services com.fingergesture/com.fingergesture.GestureAccessibilityService")
    sh("settings put secure accessibility_enabled 1"); time.sleep(3)

def add_step(label, scroll_to=True):
    tap_text("إضافة خطوة", exact=False)
    time.sleep(.8)
    for i in range(6):
        n = find(label)
        if n and n[2][3] < 2150: tap_text(label); return True
        swipe(540, 1750, 540, 900); time.sleep(.7)
    log("could not find step", label); return False

def setup():
    adb("wait-for-device"); time.sleep(5)
    for c in ["settings put global sysui_demo_allowed 1",
              "am broadcast -a com.android.systemui.demo -e command enter",
              "am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0941",
              "am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false",
              "am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 -e fully true",
              "am broadcast -a com.android.systemui.demo -e command notifications -e visible false",
              "pm grant com.fingergesture android.permission.CAMERA",
              "pm grant com.fingergesture android.permission.POST_NOTIFICATIONS",
              "settings put secure enabled_accessibility_services com.fingergesture/com.fingergesture.GestureAccessibilityService",
              "settings put secure accessibility_enabled 1",
              "settings put global window_animation_scale 0", "settings put global transition_animation_scale 0",
              "settings put global animator_duration_scale 0"]:
        sh(c)
    log("size", sh("wm size").strip(), "density", sh("wm density").strip())
    time.sleep(4); log("a11y:", sh("dumpsys accessibility | grep -i -E 'Bound|Enabled services'")[:300])

def launch():
    sh("am force-stop com.fingergesture"); time.sleep(1)
    sh("am start -n com.fingergesture/.MainActivity"); time.sleep(2.5)

def run():
    setup(); launch(); ensure_service()
    shot("01_gest_idle")
    tap_text("Workflows"); shot("02_wf_empty")
    tap_text("ورك فلو جديد"); shot("03_new_dialog")
    tap_text("سكرول تلقائي"); shot("04_new_dialog_tpl")
    tap_text("فاضي"); tap_text("إنشاء", wait=2); shot("05_editor_empty"); dump("05_editor_empty")

    tap_text("إضافة خطوة"); time.sleep(1); shot("06_add_sheet_top"); dump("06_add_sheet_top")
    swipe(540, 1750, 540, 900); time.sleep(.8); shot("07_add_sheet_mid")
    swipe(540, 1750, 540, 900); time.sleep(.8); shot("08_add_sheet_end")
    tap_text("إغلاق")

    if add_step("فتح تطبيق"):
        time.sleep(1); shot("09_app_picker"); dump("09_app_picker")
        n = find("ابحث", cls="android.widget.EditText")
        if n: tap_xy((n[2][0] + n[2][2]) / 2, (n[2][1] + n[2][3]) / 2); time.sleep(.5); typ("Settings"); time.sleep(1); shot("10_app_search")
        tap_text("Settings", exact=True, wait=1.5)
    shot("11_editor_1")
    if add_step("انتظار"):
        time.sleep(.8); shot("12_wait_dialog"); dump("12_wait_dialog"); tap_text("حفظ")
    add_step("سكرول لتحت"); time.sleep(.8)
    if add_step("فتح موقع"):
        time.sleep(.8); shot("13_url_dialog"); dump("13_url_dialog")
        n = find("https", cls="android.widget.EditText")
        if n: tap_xy(n[2][0] + 150, (n[2][1] + n[2][3]) / 2); adb("shell", "input", "keyevent", "KEYCODE_MOVE_END"); typ("example.com")
        shot("13b_url_filled"); tap_text("حفظ")
    if add_step("كتابة نص"):
        time.sleep(.8); n = find("", cls="android.widget.EditText")
        shot("14_text_dialog"); dump("14_text_dialog"); tap_text("حفظ")
    if add_step("تكرار جزء"):
        time.sleep(.8); shot("15_loop_dialog"); dump("15_loop_dialog"); tap_text("حفظ")
    time.sleep(.8); shot("16_editor_full"); dump("16_editor_full")
    swipe(540, 1700, 540, 1000); time.sleep(.6); shot("16b_editor_scrolled"); swipe(540, 1000, 540, 1700); time.sleep(.5)
    if tap_text("انتظار", exact=False, idx=1): time.sleep(.8); shot("17_edit_dialog"); dump("17_edit_dialog"); tap_text("إلغاء")
    if tap_text("⋮", idx=0): time.sleep(.8); shot("18_step_menu"); dump("18_step_menu"); tap_text("إغلاق")
    n = find("", cls="android.widget.EditText")
    if n:
        tap_xy((n[2][0] + n[2][2]) / 2, (n[2][1] + n[2][3]) / 2); time.sleep(.4)
        for _ in range(4): adb("shell", "input", "keyevent", "KEYCODE_DEL")
        typ("3"); shot("19_repeat"); adb("shell", "input", "keyevent", "KEYCODE_BACK"); time.sleep(.5)
    tap_text("→", exact=True); time.sleep(1); shot("20_wf_list"); dump("20_wf_list")
    if tap_text("⋮", idx=0): time.sleep(.8); shot("21_wf_menu"); dump("21_wf_menu"); tap_text("إغلاق")

    # second workflow for the live-run demo
    tap_text("ورك فلو جديد"); tap_text("فاضي"); tap_text("إنشاء", wait=2)
    if add_step("فتح تطبيق"):
        n = find("ابحث", cls="android.widget.EditText")
        if n: tap_xy((n[2][0] + n[2][2]) / 2, (n[2][1] + n[2][3]) / 2); time.sleep(.5); typ("Settings"); time.sleep(1)
        tap_text("Settings", exact=True, wait=1.5)
    if add_step("انتظار"): tap_text("حفظ")
    add_step("سكرول لتحت"); add_step("سكرول لتحت"); add_step("سكرول لفوق")
    shot("23_demo_editor"); dump("23_demo_editor")
    tap_text("→", exact=True); time.sleep(1)

    # third: template
    tap_text("ورك فلو جديد"); tap_text("سكرول تلقائي"); tap_text("إنشاء", wait=2); shot("24_template_editor")
    tap_text("→", exact=True); time.sleep(1); shot("25_wf_list_3"); dump("25_wf_list_3")

    # picker flow (needs accessibility service)
    ensure_service()
    tap_text("تعديل", idx=0, wait=1.5)
    if add_step("ضغطة على نقطة"):
        time.sleep(3); shot("30_pick_1")
        swipe(300, 900, 760, 1300, 700); time.sleep(.8); shot("31_pick_2")
        tap_xy(540, 2080); time.sleep(1); shot("32_pick_nav_guess")
        tap_xy(540, 2080); time.sleep(1)
        tap_xy(300, 2224); time.sleep(2); shot("33_after_confirm")

    # live run demo (screen record)
    launch(); tap_text("Workflows"); time.sleep(1); ensure_service(); shot("34_wf_list_ready")
    rec = subprocess.Popen(["adb", "shell", "screenrecord", "--time-limit", "28", "--size", "540x1200", "/sdcard/run.mp4"])
    time.sleep(1.5)
    tap_text("▶ تشغيل", idx=1); time.sleep(5); shot("40_run_a"); time.sleep(3); shot("41_run_b"); time.sleep(4); shot("42_run_c")
    time.sleep(8)
    try: rec.wait(timeout=40)
    except Exception: pass
    adb("pull", "/sdcard/run.mp4", f"{OUT}/run.mp4"); log("run.mp4 pulled")

    # gestures tab, camera running
    launch(); ensure_service(); tap_text("تشغيل", exact=True, wait=3); shot("50_gest_running")
    log("done")

try: run()
except Exception as e: log("FATAL", repr(e))
