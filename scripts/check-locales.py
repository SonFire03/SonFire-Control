"""Check completeness and formatting arguments in all shipped translations."""
import re
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1] / "app/src/main/res"
base = {node.attrib["name"]: node.text or "" for node in ET.parse(root / "values/strings.xml").getroot()}
pattern = re.compile(r"%\d+\$[0-9.]*[sdf]|%%")
for locale in ("en", "zh-rCN", "ja", "hi", "ru", "ar", "de", "es", "pt"):
    translated = {node.attrib["name"]: node.text or "" for node in ET.parse(root / f"values-{locale}/strings.xml").getroot()}
    assert translated.keys() == base.keys(), locale
    for key, value in translated.items():
        assert value.strip('"').strip(), (locale, key)
        assert "ZXQ" not in value, (locale, key)
        assert sorted(pattern.findall(value)) == sorted(pattern.findall(base[key])), (locale, key)
    print(f"{locale}: {len(translated)} textes, arguments conservés")
