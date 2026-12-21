"""Prepare the two offline shelves. Python 3.11+, paths relative to project root."""
from pathlib import Path
import csv, hashlib, json, re, sqlite3, sys
from collections import defaultdict

source = Path(sys.argv[1])
target = Path(sys.argv[2])
assets = Path(sys.argv[3])
target.mkdir(exist_ok=True,parents=True)
assets.mkdir(exist_ok=True,parents=True)
groups = {
 "التفسير": [
  "mok",
  4999,
  6799,
  2536,
  4215,
  923
 ],
 "المعاني": [
  "moy",
  2702,
  1153,
  2364,
  941,
  202
 ],
 "معاني الكلمات": [
  1095,
  588,
  2981,
  4437,
  2466,
  4448
 ],
 "التجويد": [
  5690,
  4504,
  5194,
  5402,
  4509,
  2048
 ],
 "الوقف والابتداء": [
  5057,
  4504,
  277,
  2043,
  1070,
  5446
 ],
 "النحو والصرف": [
  4122,
  2612,
  2010,
  3106,
  4092,
  1152
 ],
 "المتشابهات": [
  3222,
  3871,
  2497,
  1846,
  3630,
  4939
 ],
 "أسباب النزول": [
  4950,
  2301,
  2536,
  2305,
  4215,
  4918
 ],
 "مقاصد السور": [
  4899,
  4958,
  4767,
  4448,
  3629,
  4769
 ],
 "مناسبات الآيات": [
  4958,
  4899,
  3629,
  4939,
  4769,
  3049
 ],
 "التدبر والهدايات": [
  3486,
  4205,
  6799,
  3909,
  4083,
  4767
 ],
 "آيات الأحكام": [
  693,
  2176,
  2471,
  2663,
  3428,
  1380
 ],
 "البلاغة": [
  1494,
  1565,
  1684,
  6413,
  4967,
  2637
 ],
 "توجيه القراءات": [
  2049,
  1046,
  1377,
  1692,
  4507,
  5487
 ],
 "علوم القرآن": [
  2951,
  3486,
  4083,
  4939,
  5538,
  4448
 ],
 "الناسخ والمنسوخ": [
  2970,
  257,
  1154,
  1731,
  2140,
  5319
 ]
}
core = {'mok','moy',1095,5690,5057,4122,3222}
def read(path):
    return json.loads(path.read_bytes())

verses=read(Path('src/assets/editions/verses.json'))
ids={(v[0],v[2]):i for i,v in enumerate(verses)}
names={v[0]:v[1] for v in verses}
assert len(ids)==6236
# The numeric keys below are local to this exact ordering of the OpenITI index.
if hashlib.sha256((source/'open.tsv').read_bytes()).hexdigest()!='10a025fcfc1bf96d218096f0dfe1d9416f9ff277f092c42622cb012cc4da2a61':
    raise ValueError("Use OpenITI_metadata_2025-1-9.tsv from the pinned release")
metadata=list(csv.DictReader((source/'open.tsv').open(encoding='utf8'),delimiter='\t'))
records=list({r['book']:r for r in metadata if r['language']=='ara' and r['uncorrected_OCR']!='True'}.values())
authors=dict(zip(sorted({x for group in groups.values() for x in group if type(x)==int}),
'الفراء|أبو عبيد القاسم بن سلام|ابن سعدان|ابن قتيبة|إسماعيل القاضي|الطبري|الزجاج|ابن مجاهد|ابن الأنباري|السجستاني|النحاس|النحاس|النحاس|ابن خالويه|الجصاص|الرماني|الخطابي|الباقلاني|ابن زنجلة|هبة الله بن سلامة|الخطيب الإسكافي|مكي بن أبي طالب|الداني|الداني|الداني|ابن حزم|البيهقي|الواحدي|الواحدي|المجاشعي|الراغب الأصفهاني|الكيا الهراسي|الكرماني|البغوي|قوام السنة|الزمخشري|ابن العربي|النيسابوري|ابن الجوزي|ابن الجوزي|ابن الجوزي|الرازي|العكبري|السخاوي|القرطبي|النووي|ابن الزبير الغرناطي|ابن الزبير الغرناطي|ابن جماعة|ابن جزي|ابن القيم|السمين الحلبي|ابن هشام|ابن كثير|ابن كثير|ابن الهائم|الفيروزآبادي|ابن الجزري|ابن الجزري|ابن الجزري|البقاعي|البقاعي|السيوطي|السيوطي|السيوطي|السيوطي|السيوطي|السيوطي|المحلي والسيوطي|زكريا الأنصاري|الطيبي|مرعي الكرمي|ابن بلبان|الأشموني|البنا الدمياطي|ابن عقيلة المكي|الجمزوري|الرافعي|السعدي'.split('|'),strict=True))
titles={1095:'نزهة القلوب في تفسير غريب القرآن',5690:'تحفة الأطفال',4122:'أسئلة وأجوبة في إعراب القرآن',3222:'هداية المرتاب',5057:'المقصد لتلخيص ما في المرشد في الوقف والابتداء',4504:'المقدمة الجزرية',6799:'تيسير الكريم الرحمن',3428:'الجامع لأحكام القرآن',5194:'المفيد في التجويد',4999:'تفسير الجلالين',4215:'تفسير القرآن العظيم'}
def norm(s):
    return re.sub('[ـً-ٰٟۖ-ۭ]','',s).translate(str.maketrans('أإآٱى','ااااي'))

def connect(path):
    db=sqlite3.connect(path)
    db.executescript("""
    PRAGMA user_version=2;
    CREATE TABLE entries(book TEXT,n INTEGER,title TEXT,body TEXT,PRIMARY KEY(book,n));
    CREATE TABLE links(book TEXT,verse INTEGER,n INTEGER,PRIMARY KEY(book,verse,n));
    CREATE TABLE books(id TEXT PRIMARY KEY,title TEXT,author TEXT,source TEXT,total INTEGER);
    CREATE TABLE categories(name TEXT,book TEXT,level INTEGER);
    """)
    return db

def pages(txt):
    while len(txt)>4000:
        cut=max(txt.rfind('\n',0,4000),txt.rfind(' ',0,4000))
        if cut<1500:cut=4000
        yield txt[:cut]
        txt=txt[cut:]
    if txt.strip():yield txt

def sections(data):
    data=data.split('#META#Header#End#')[-1].replace('\n~~',' ')
    data=re.sub(r'PageV\d+P\d+\w?|\bms\d+\b|#####ENDNOTES#','',data)
    data=re.sub(r'(?m)^# ','',data)
    passage=re.compile(r'(?m)^### \|\| \[(\d+)\.(\d+)(?:-(\d+))?\]\s*$')
    if passage.search(data):
        chunks=passage.split(re.sub(r'(?m)^### \| \[\d+ - سورة .*?\]\s*$','',data))
        if chunks[0].strip():yield 'مقدمة',chunks[0].strip(),[]
        for j in range(1,len(chunks),4):
            a,b,c,body=chunks[j:j+4]
            sura,start,end=int(a),int(b),int(c or b)
            valid=(sura,start) in ids and (sura,end) in ids and start<=end
            label=names.get(sura,str(sura))+' · '+b+('–'+c if c else '')
            yield label,body.strip(),[ids[sura,n] for n in range(start,end+1)] if valid else []
    else:
        for part in re.split(r'(?m)(?=^### [|$]+ *(?!(?:\d+ *[-.:]|\d+ *$)))',data):
            part=re.sub(r'(?m)^### [|$]+ *(?:(?:AUTO|CHECK) *)?','',part).strip()
            if not part:continue
            title=part.splitlines()[0][:72]
            refs=[]
            if title.startswith('سورة '):
                for a,name in names.items():
                    if re.match(r'^سورة '+re.escape(norm(name))+r'(?:\s|$)',norm(title)):
                        refs=[-a]
                        break
            yield title,part,refs

def add(db,key):
    if key in ('mok','moy'):
        title,author,link,ver=('المختصر في تفسير القرآن الكريم','مركز تفسير للدراسات القرآنية','mokhtasar','1.0.0') if key=='mok' else ('التفسير الميسر','نخبة من العلماء','moyassar','1.0.1')
        url='QuranEnc.com · '+ver+' · https://quranenc.com/ar/browse/arabic_'+link
        stream=[]
        for a in range(1,115):
            for v in read(source/key/f'{a}.json')['result']:
                b=int(v['aya'])
                assert int(v['sura'])==a and ids[a,b]==len(stream) and v['translation'].strip() and not v['footnotes']
                stream.append((names[a]+' · '+str(b),v['translation'],[ids[a,b]]))
        assert len(stream)==6236
    else:
        meta=records[key]
        title=titles.get(key,meta['title_ar'].split(' ::')[0].strip())
        author=authors[key]
        url='OpenITI · CC BY-NC-SA 4.0 · تنسيق وفهرسة\nhttps://github.com/OpenITI/RELEASE/blob/master/'+meta['local_path']
        stream=sections((source/'raw'/str(key)).read_text(encoding='utf8'))
    n=0
    for heading,value,refs in stream:
        for piece in pages(value):
            db.execute('insert into entries values(?,?,?,?)',(key,n,heading,piece))
            db.executemany('insert into links values(?,?,?)',[(key,v,n) for v in refs])
            n+=1
    assert n
    db.execute('insert into books values(?,?,?,?,?)',(key,title,author,url,n))
    return dict(id=str(key),title=title,author=author,source=url,total=n,core=key in core)
def morphology(db):
    terms=read(source/'terms.json')
    tags={k:v for t in ['types','particles','noun_forms','noun_grammar','attrs','verb_tenses','verb_grammar'] for k,v in terms[t].items()}
    db.execute('create table morph(verse integer primary key,detail text)')
    lines=defaultdict(list)
    for line in (source/'morph.txt').read_text(encoding='utf8').splitlines():
        if not line.strip():continue
        address,part,kind,attrs=line.split('\t')
        a,b,word,sub=map(int,address.split(':'))
        fields=attrs.split('|')
        root=next((f[5:] for f in fields if f.startswith('ROOT:')),'')
        detail=[terms['types'].get(kind,'حرف')]
        for f in fields:
            if f in tags:detail.append(tags[f])
            if f.startswith('VF:') and f[3:].isdigit():
                forms=terms['verb_forms_quad' if len(root)==4 else 'verb_forms_tri']
                num=int(f[3:])
                if 1<=num<=len(forms):detail.append('باب '+forms[num-1])
        if root:detail.append('الجذر '+root)
        lines[ids[a,b]].append(str(word)+' · '+part+'   '+ '، '.join(detail))
    assert len(lines)==6236
    db.executemany('insert into morph values(?,?)',[(v,'\n'.join(t)) for v,t in lines.items()])

paths=[assets/'essential.sqlite',target/'Masahif-Library-0.0.2.sqlite']
dbs=[connect(p) for p in paths]
catalog={}
for group,keys in groups.items():
    for pos,key in enumerate(keys):
        db=dbs[int(key not in core)]
        if key not in catalog:catalog[key]=add(db,key)
        db.execute('insert into categories values(?,?,?)',(group,key,pos//2))
morphology(dbs[0])
for db in dbs:
    db.commit()
    assert db.execute('pragma integrity_check').fetchone()==('ok',)
    print(db.execute('select count(*) from books').fetchone(),db.execute('select count(*) from entries').fetchone())
    db.close()
def sign(p):
    with p.open('rb') as f:return [p.stat().st_size,hashlib.file_digest(f,'sha256').hexdigest()]
(assets/'catalog.json').write_text(json.dumps(dict(groups=groups,books=list(catalog.values()),files=list(map(sign,paths))),ensure_ascii=False),encoding='utf8')
