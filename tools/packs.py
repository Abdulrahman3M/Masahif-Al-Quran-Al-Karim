"""Build self-contained edition archives and the matching Android import catalog."""
from pathlib import Path
import hashlib, json, shutil, sys, zipfile

source = Path("src/assets")
out = Path(sys.argv[1])
lite = out / "lite"
lite.mkdir(parents=True, exist_ok=True)
for file in source.iterdir():
    if file.is_file():
        shutil.copyfile(file, lite / file.name)

catalog = []
for key, file, folder in [
    ("Shamarly", "Shamarly", None), ("Madinah-1405", "Hafs", "fonts"),
    ("Madinah-1422", "1422", "v2"), ("Madinah-1439", "1439", None)
]:
    items = ["editions/verses.json", f"editions/{file}.mushaf"]
    if folder:
        items += [f"{folder}/{page}.ttf" for page in range(1,605)]
    else:
        items.append("39.ttf")
    archive = out / f"Masahif-{key}.zip"
    with zipfile.ZipFile(archive, "w") as package:
        for name in items:
            info = zipfile.ZipInfo(name)
            package.writestr(info, (source/name).read_bytes(), zipfile.ZIP_DEFLATED, 6)
    with zipfile.ZipFile(archive) as package:
        for name in items:
            if package.read(name) != (source/name).read_bytes():
                raise ValueError(name)
    with archive.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    catalog.append(dict(name=archive.name, size=archive.stat().st_size, sha256=digest))
(lite/"packs.json").write_text(json.dumps(catalog),encoding="utf-8")
print(catalog)