import subprocess
import time
import xml.etree.ElementTree as ET

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, stderr=subprocess.STDOUT)

def dump():
    try:
        adb("shell", "uiautomator", "dump", "/sdcard/window.xml")
        xml=adb("exec-out", "cat", "/sdcard/window.xml")
        return ET.fromstring(xml)
    except Exception:
        print(adb("logcat", "-d", "-s", "AndroidRuntime:E", "FinMate:E"))
        raise

def tap(text):
    for attempt in range(4):
        root=dump()
        for node in root.iter("node"):
            label=node.attrib.get("text","")
            if text in label:
                b=node.attrib.get("bounds","")
                import re
                pts=list(map(int,re.findall(r"\d+",b)))
                if len(pts)==4:
                    adb("shell","input","tap",str((pts[0]+pts[2])//2),str((pts[1]+pts[3])//2))
                    time.sleep(1)
                    return
        # Move the scrollable list when the control is below the fold.
        adb("shell","input","swipe","530","1450","530","550","350")
        time.sleep(1)
    raise AssertionError("Missing control: "+text+"; visible text: "+str([n.attrib.get("text") for n in root.iter("node")]))

try:
    tap("Покупки")
    root=dump()
    inp=next((n for n in root.iter("node") if n.attrib.get("class")=="android.widget.EditText"),None)
    assert inp is not None, "Shopping EditText not found"
    import re
    pt=list(map(int,re.findall(r"\d+",inp.attrib.get("bounds",""))))
    adb("shell","input","tap",str((pt[0]+pt[2])//2),str((pt[1]+pt[3])//2))
    adb("shell","input","text","milk,bread")
    adb("shell","input","keyevent","4")
    time.sleep(1)
    tap("Разобрать список")
    adb("shell","input","keyevent","4")
    tap("Добавить все")
    root=dump()
    labels=[n.attrib.get("text","") for n in root.iter("node")]
    assert any("milk"==x for x in labels), labels
    assert any("bread"==x for x in labels), labels
    assert "com.finmate.personal.v13" in adb("shell","pidof","com.finmate.personal.v13"), "Application stopped"
    print("ANDROID SMOKE PASSED: manual two-item shopping save and render")
except Exception:
    print(adb("logcat","-d","-s","AndroidRuntime:E","FinMate:E"))
    raise
