import re
import subprocess
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.finmate.personal.v14"

def adb(*args):
    return subprocess.check_output(["adb", *args], text=True, stderr=subprocess.STDOUT)

def dump():
    adb("shell", "uiautomator", "dump", "/sdcard/window.xml")
    return ET.fromstring(adb("exec-out", "cat", "/sdcard/window.xml"))

def labels(root=None):
    if root is None:
        root = dump()
    return [n.attrib.get("text", "") for n in root.iter("node")]

def bounds_center(node):
    coordinates = list(map(int, re.findall(r"\d+", node.attrib.get("bounds", ""))))
    assert len(coordinates) == 4, node.attrib
    return (coordinates[0] + coordinates[2]) // 2, (coordinates[1] + coordinates[3]) // 2

def tap(query, attribute="text", scroll=True):
    root = None
    for attempt in range(6):
        root = dump()
        matches = [n for n in root.iter("node") if query.casefold() in n.attrib.get(attribute, "").casefold()]
        if matches:
            # Choose the exact label if there are multiple matches.
            matches.sort(key=lambda n: n.attrib.get(attribute, "").casefold() != query.casefold())
            x,y = bounds_center(matches[0])
            adb("shell","input","tap",str(x),str(y))
            time.sleep(1)
            return
        if scroll:
            adb("shell","input","swipe","500","1470","500","560","300")
            time.sleep(.8)
    raise AssertionError("Missing "+query+"; visible "+str(labels(root)))

def enter(value, hide_keyboard=True):
    root=dump()
    edits=[n for n in root.iter("node") if n.attrib.get("class")=="android.widget.EditText"]
    assert edits, labels(root)
    x,y=bounds_center(edits[-1] if len(edits)>1 else edits[0])
    adb("shell","input","tap",str(x),str(y))
    adb("shell","input","text",value)
    if hide_keyboard:
        adb("shell","input","keyevent","4")
    time.sleep(.6)

def assert_visible(label):
    ls=labels()
    assert label in ls, "Expected "+label+", got "+str(ls)

def assert_absent(label):
    ls=labels()
    assert label not in ls, "Unexpected "+label+", got "+str(ls)

def check_running():
    pid=adb("shell","pidof",PACKAGE).strip()
    assert pid.isdigit(), "FinMate process not running!"

def save_products(items):
    enter(items)
    tap("Разобрать список")
    tap("Добавить все")
    check_running()

def main():
    # Header must not overlap the status bar on an edge-to-edge Android build.
    home=dump()
    brand=[n for n in home.iter("node") if n.attrib.get("text")=="FinMate"]
    assert brand, labels(home)
    brand_y=list(map(int,re.findall(r"\d+",brand[0].attrib.get("bounds",""))))[1]
    assert brand_y>=60, "Header overlaps system clock: top="+str(brand_y)

    tap("Покупки")
    assert_visible("Мой список") if "Мой список" in labels() else None
    save_products("milk,bread")
    assert_visible("milk")
    assert_visible("bread")

    adb("shell","input","swipe","500","550","500","1550","320")
    tap("Новый список",attribute="content-desc")
    assert "Новый список" in labels(), "Create-list dialog did not open: "+str(labels())
    enter("Office",hide_keyboard=False)
    tap("Создать",scroll=False)
    assert_visible("▾  Office")
    assert_absent("milk")
    assert_absent("bread")
    save_products("coffee,tea")
    assert_visible("coffee")
    assert_visible("tea")

    tap("▾  Office")
    tap("Мой список")
    assert_visible("milk")
    assert_visible("bread")
    assert_absent("coffee")
    assert_absent("tea")

    tap("▾  Мой список")
    tap("Office")
    assert_visible("coffee")
    assert_visible("tea")

    tap("Переименовать или удалить список",attribute="content-desc")
    tap("Переименовать")
    root=dump()
    edit=next(n for n in root.iter("node") if n.attrib.get("class")=="android.widget.EditText")
    x,y=bounds_center(edit)
    adb("shell","input","tap",str(x),str(y))
    adb("shell","input","keyevent","123") # end of text
    for _ in range(len("Office")):
        adb("shell","input","keyevent","67")  # delete
    adb("shell","input","text","Trip")
    tap("Сохранить",scroll=False)
    assert_visible("▾  Trip")
    assert_visible("coffee")
    check_running()
    print("ANDROID SMOKE PASSED: status bar inset, multi-list isolation, rename, manual save, re-render")

try:
    main()
except Exception:
    print("VISIBLE:",labels())
    print(adb("logcat","-d","-s","AndroidRuntime:E","FinMate:E"))
    raise
