"""Build the optional SQLite shelf from numbered source PDFs in Reader order."""
import argparse
import hashlib
import io
import re
import sqlite3
import subprocess
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image


def encode(path):
    with Image.open(path) as page:
        assert max(page.size) >= 1400
        for quality in (74, 58):
            output = io.BytesIO()
            page.save(output, format="WEBP", quality=quality, method=3)
            if output.tell() <= 150000:
                break
        if output.tell() > 900000:
            raise ValueError(f"Page exceeds size budget: {path}")
        image = output.getvalue()
        with Image.open(io.BytesIO(image)) as check:
            check.load()
            assert check.size == page.size
        return image


def add_book(db, index, pdf, scratch):
    info = subprocess.check_output(["pdfinfo", str(pdf)])
    count = int(re.search(rb"Pages:\s+(\d+)", info)[1])
    if not 600 <= count <= 1000:
        raise ValueError((pdf, count))
    with pdf.open("rb") as source:
        digest = hashlib.file_digest(source, "sha256").hexdigest()
    with db, tempfile.TemporaryDirectory(dir=scratch) as folder, ThreadPoolExecutor(4) as pool:
        db.execute("INSERT INTO books VALUES (?,?,?)", (index, count, digest))
        for first in range(1, count+1, 24):
            last = min(count, first+23)
            subprocess.run(["pdftoppm", "-f", str(first), "-l", str(last),
                            "-scale-to", "1450", str(pdf), str(Path(folder)/"page")], check=True)
            files = sorted(Path(folder).glob("page-*.ppm"))
            if [int(p.stem.split("-")[1]) for p in files] != list(range(first,last+1)):
                raise ValueError("Missing or unordered page")
            for pos, image in enumerate(pool.map(encode, files), first-1):
                db.execute("INSERT INTO pages VALUES (?,?,?)", (index, pos, image))
            for path in files:
                path.unlink()
    print(index, count, digest, flush=True)


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("source", type=Path)
    cli.add_argument("output", type=Path)
    cli.add_argument("metadata", type=Path)
    cli.add_argument("--wait", action="store_true")
    args = cli.parse_args()
    db = sqlite3.connect(args.output)
    db.executescript("""
    CREATE TABLE IF NOT EXISTS books(id INTEGER PRIMARY KEY, pages INTEGER, sha256 TEXT);
    CREATE TABLE IF NOT EXISTS pages(book INTEGER, page INTEGER, image BLOB NOT NULL);
    CREATE UNIQUE INDEX IF NOT EXISTS by_page ON pages(book,page);
    """)
    pending = set(range(20)) - {r[0] for r in db.execute("SELECT id FROM books")}
    while pending:
        for index in sorted(pending):
            pdf = args.source / f"{index}.pdf"
            if args.wait:
                if not pdf.exists() or pdf.stat().st_size < 1000000:
                    continue
                with pdf.open("rb") as stream:
                    stream.seek(-1024,2)
                    if b"%%EOF" not in stream.read():
                        continue
            add_book(db,index,pdf,args.source)
            pending.remove(index)
            break
        else:
            import time
            time.sleep(15)
    assert db.execute("PRAGMA integrity_check").fetchone() == ("ok",)
    assert db.execute("SELECT count(*) FROM books").fetchone()[0] == 20
    for book,count in db.execute("SELECT id,pages FROM books"):
        assert db.execute("SELECT count(*),min(page),max(page) FROM pages WHERE book=?", (book,)).fetchone() == (count,0,count-1)
    db.close()
    size = args.output.stat().st_size
    assert size < 2**31
    with args.output.open("rb") as source:
        digest = hashlib.file_digest(source, "sha256").hexdigest()
    args.metadata.write_text(f"{size} {digest}\n", encoding="ascii")
