package masahif.alquran.alkarim

import android.app.*
import android.os.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import android.text.*
import android.net.Uri
import android.util.LruCache
import java.util.concurrent.Executors
import java.util.concurrent.Future

class Reader:Activity(){
    private val packs by lazy { EditionPacks(this) }
    val pref by lazy {getSharedPreferences("reader2",MODE_PRIVATE)}
    val night get()=pref.getBoolean("night",false)
    val uth by lazy {Typeface.createFromAsset(assets,"39.ttf")}
    val ui by lazy {Typeface.createFromAsset(assets,"medium.ttf")}
    lateinit var library:Library
    lateinit var layout:Layout
    lateinit var currentFont:Typeface
    lateinit var firstFont:Typeface
    private val fonts=LruCache<String,Typeface>(5)
    private val worker=Executors.newSingleThreadExecutor()
    private var task:Future<*>?=null
    private var generation=0
    private lateinit var root:Sky
    private lateinit var body:LinearLayout
    private var sheet:View?=null
    private var tools=true
    private var busy=false
    var practice=false
    var selected=-1
    var page=1
    val revealed=HashSet<Int>()
    fun dp(value:Int)=(value*resources.displayMetrics.density+.5f).toInt()
    private fun ar(n:Int)=String.format(java.util.Locale("ar"),"%d",n)
    private fun box(horizontal:Boolean=false)=LinearLayout(this).apply{
        orientation=if(horizontal)LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
        gravity=Gravity.CENTER
    }
    private fun shape(color:Int,r:Int=14)=GradientDrawable().apply{
        setColor(color);cornerRadius=dp(r).toFloat();setStroke(dp(1),0x88d7ad61.toInt())
    }
    private fun label(s:CharSequence,size:Int=16,color:Int=gold)=TextView(this).apply{
        text=s;textSize=size.toFloat();setTextColor(color);gravity=Gravity.CENTER
        typeface=ui;setPadding(dp(4),dp(3),dp(4),dp(3))
    }
    private fun button(s:String,size:Int=15,action:()->Unit)=label(s,size).apply{
        minHeight=dp(44);isFocusable=true;setOnClickListener{action()}
    }
    private fun LinearLayout.flex(v:View,weight:Float=1f){
        addView(v,LinearLayout.LayoutParams(0,-1,weight))
    }
    private fun message(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.statusBarColor=navy;window.navigationBarColor=navy
        root=Sky(this)
        root.layoutDirection=View.LAYOUT_DIRECTION_RTL
        root.setOnApplyWindowInsetsListener{v,i->
            v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom);i
        }
        setContentView(root)
        tools=pref.getBoolean("show",true)
        val saved=pref.getInt("edition",1).coerceIn(0,3)
        if(packs.ready(saved))load(saved,pref.getInt("page",1))
        else{
            val available=editions.indices.firstOrNull{packs.ready(it)}
            if(available==null)books() else load(available,1)
        }
    }
    private fun font(book:Int,n:Int):Typeface{
        if(book==0||book==3)return uth
        val path=(if(book==2)"v2/" else "fonts/")+"$n.ttf"
        fonts.get(path)?.let{return it}
        val face=if(packs.lite)android.graphics.fonts.Font.Builder(packs.font(book,path)).build()
            else android.graphics.fonts.Font.Builder(assets,path).build()
        val family=android.graphics.fonts.FontFamily.Builder(face).build()
        return Typeface.CustomFallbackBuilder(family).setStyle(face.style).build().also{fonts.put(path,it)}
    }
    private fun load(book:Int,n:Int,id:Int=-1){
        if(busy)return
        busy=true
        close()
        val previous=if(::layout.isInitialized)layout else null
        val progress=label("جارٍ تجهيز المصحف…",18).apply{setBackgroundColor(navy);isClickable=true}
        if(previous==null||previous.book!=book)root.addView(progress)
        worker.submit{
            try{
                val data=if(::library.isInitialized)library else Library(packs,book)
                val next=if(previous?.book==book)previous else Layout(packs,book)
                val dest=if(id>=0)next.locations[id] else n.coerceIn(1,next.last)
                val opening=font(book,1)
                val face=font(book,dest)
                runOnUiThread{
                    if(isDestroyed||isFinishing)return@runOnUiThread
                    library=data;layout=next;page=dest;selected=id
                    firstFont=opening;currentFont=face;revealed.clear();busy=false
                    pref.edit().putInt("edition",book).putInt("page",page).apply()
                    display()
                }
            }catch(e:Exception){
                runOnUiThread{
                    busy=false;root.removeView(progress)
                    if(previous==null)root.addView(button("تعذر فتح المصحف · إعادة المحاولة"){load(book,n,id)})
                    else message("تعذر فتح الصفحة. احتفظنا بموضعك السابق.")
                }
            }
        }
    }
    override fun onDestroy(){generation++;shelf.stop();worker.shutdownNow();super.onDestroy()}
    fun go(n:Int,id:Int=-1){if(n in 1..layout.last)load(layout.book,n,id)}
    private fun open(id:Int)=go(layout.locations[id],id)
    private fun anchor()=if(selected>=0)selected else layout.first[page]
    fun toggleTools(){tools=!tools;display()}
    private fun icon(number:Int,desc:String,action:()->Unit)=ImageButton(this).apply{
        setImageResource(resources.getIdentifier("m$number","drawable",packageName))
        setColorFilter(gold);setBackgroundColor(Color.TRANSPARENT);contentDescription=desc
        setOnClickListener{action()}
    }
    private fun display(){
        if(busy)return
        close();root.removeAllViews()
        val col=box()
        col.setPadding(dp(8),0,dp(8),0)
        root.addView(col)
        val v=library.verses[layout.first[page]]
        if(tools){
            val top=box(true)
            top.addView(icon(1,"البحث"){find()},dp(46),-1)
            top.flex(button("مصاحف القرآن الكريم",19){books()}.apply{typeface=uth})
            top.addView(icon(2,"الإعدادات"){settings()},dp(46),-1)
            col.addView(top,-1,dp(50))
            val nav=box(true)
            nav.background=shape(0xff102c3b.toInt(),20)
            nav.addView(button("›",24){go(page-1)},dp(44),-1)
            nav.flex(button("الجزء "+ar(v.getInt(6))+" ▾"){index(1)})
            nav.flex(button("سورة "+v.getString(1)+" ▾"){index(0)},1.5f)
            nav.addView(button("‹",24){go(page+1)},dp(44),-1)
            col.addView(nav,-1,dp(42))
        }
        val taj=layout.book!=0 && !practice && pref.getBoolean("tajweed",false)
        val paper=if(taj)coloredPage() else Folio(this)
        paper.contentDescription=editions[layout.book]+" · "+ar(page)
        col.addView(paper,LinearLayout.LayoutParams(-1,0,1f).apply{setMargins(0,dp(6),0,dp(4))})
        if(!tools)return
        val strip=box(true)
        val pages=button(ar(page)+" / "+ar(layout.last),13){jump()}
        strip.addView(pages,dp(86),-1)
        val slider=SeekBar(this).apply{
            max=layout.last-1;progress=page-1
            contentDescription="الانتقال إلى صفحة"
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar,n:Int,user:Boolean){pages.text=ar(n+1)+" / "+ar(layout.last);if(user && !s.isPressed)go(n+1)}
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){go(s.progress+1)}
            })
        }
        strip.flex(slider)
        if(layout.book!=0 && !practice)strip.addView(button(if(taj)"الطبعة" else "تجويد",13){toggle("tajweed",false);display()},dp(60),-1)
        strip.addView(button("☰",21){menu()}.apply{contentDescription="القائمة"},dp(44),-1)
        strip.addView(button(if(night)"☀" else "☾",22){toggle("night",false);display()},dp(44),-1)
        col.addView(strip,-1,dp(36))
        val dock=box(true)
        dock.background=shape(0xff102838.toInt(),26)
        fun tab(icon:Int,s:String,action:()->Unit){
            val cell=button(s,12,action)
            val d=getDrawable(resources.getIdentifier("m$icon","drawable",packageName))!!.mutate()
            d.setTint(gold);d.setBounds(0,0,dp(25),dp(25))
            cell.setCompoundDrawables(null,d,null,null)
            cell.gravity=Gravity.CENTER
            dock.flex(cell)
        }
        tab(0,"الفهرس"){index(0)}
        tab(3,"المصاحف"){books()}
        tab(5,if(practice)"إنهاء" else "تسميع"){practice=!practice;revealed.clear();selected=-1;display()}
        tab(4,"علاماتي"){bookmarks()}
        tab(13,"ملاحظات"){verse(anchor())}
        col.addView(dock,-1,dp(62))
    }

    private fun close(){
        generation++;task?.cancel(true)
        sheet?.let{root.removeView(it)}
        sheet=null;settingsChild=false;studyBack=null
    }
    private fun panel(title:String){
        close()
        val screen=box()
        screen.setBackgroundColor(navy)
        val bar=box(true)
        bar.addView(button("رجوع"){backPanel()},dp(66),-1)
        bar.flex(label(title,19))
        screen.addView(bar,-1,dp(56))
        body=box();body.gravity=Gravity.TOP
        body.setPadding(dp(14),dp(6),dp(14),dp(20))
        screen.addView(ScrollView(this).apply{addView(body,-1,-2)},-1,-1)
        sheet=screen;root.addView(screen)
    }
    override fun onBackPressed(){
        when{
            sheet!=null->backPanel()
            practice->{practice=false;revealed.clear();display()}
            !tools->toggleTools()
            else->super.onBackPressed()
        }
    }
    private fun put(view:View){
        body.addView(view,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)})
    }
    private fun row(s:String,action:()->Unit){
        put(button(s,16,action).apply{background=shape(jade);setTextColor(Color.WHITE);setPadding(dp(9),dp(12),dp(9),dp(12))})
    }
    private fun input(h:String)=EditText(this).apply{
        hint=h;setHintTextColor(0xffbac8d4.toInt());setTextColor(Color.WHITE)
        background=shape(0xff132c44.toInt());setPadding(dp(12),dp(12),dp(12),dp(12));setSingleLine()
        put(this)
    }
    private fun ref(id:Int):String{
        val v=library.verses[id]
        return v.getString(1)+" · "+ar(v.getInt(2))+" · ص "+ar(layout.locations[id])
    }
    private fun text(id:Int)=library.verses[id].getString(3)
    private fun ayah(value:CharSequence)=label(value,22*pref.getInt("zoom",100).coerceIn(80,160)/100,Color.WHITE).apply{typeface=uth;setLineSpacing(dp(5).toFloat(),1f)}
    private fun menu(){
        panel("مصاحف القرآن الكريم")
        row(editions[layout.book]+" · "+ref(anchor())){close()}
        row("المتشابهات اللفظية"){find(-1)}
        row("المكتبة القرآنية"){catalog()}
        row("المصاحف والتنزيلات"){books()}
        row("العلامات والملاحظات"){bookmarks()}
        row("الإعدادات والمظهر"){settings()}
        put(label("اضغط مطولًا على آية لمقارنتها أو حفظها. المس وسط الصفحة لإخفاء الأدوات أو إظهارها."))
    }
    private fun jump(){
        panel("الانتقال إلى صفحة")
        val field=input("من ١ إلى "+ar(layout.last))
        field.inputType=InputType.TYPE_CLASS_NUMBER
        row("انتقال"){
            val n=field.text.toString().toIntOrNull()?:0
            if(n in 1..layout.last)go(n) else field.error="رقم الصفحة خارج النطاق"
        }
    }
    private fun index(tab:Int){
        panel("الفهرس")
        val tabs=box(true)
        listOf("السور","الأجزاء","الأحزاب").forEachIndexed{i,s->tabs.flex(button(s){index(i)})}
        body.addView(tabs,-1,dp(48))
        var prior=0
        library.verses.forEachIndexed{i,v->
            val n=v.getInt(if(tab==0)0 else tab+5)
            if(n!=prior){
                prior=n
                val title=when(tab){0->ar(n)+" · "+v.getString(1);1->"الجزء "+ar(n);else->"الحزب "+ar(n)}
                row(title+"   ·   ص "+ar(layout.locations[i])){open(i)}
            }
        }
    }
    private fun find(source:Int?=null){
        panel(when(source){null->"البحث في القرآن";-1->"البحث عن المتشابهات";else->"اختر آية للمقارنة"})
        val field=input("عبارة أو مرجع مثل ٢:٢٥٥")
        val owner=body
        val lookup=Runnable{
            if(sheet==null||body!==owner)return@Runnable
            body.removeViews(1,body.childCount-1)
            val query=normalize(field.text.toString()).map{it.digitToIntOrNull()?.digitToChar()?:it}.joinToString("")
            if(query.isEmpty())return@Runnable
            val ids=library.search.indices.filter{i->
                val v=library.verses[i]
                i!=source && (query in library.search[i]||query==v.getInt(0).toString()+":"+v.getInt(2))
            }
            put(label(ar(ids.size)+" نتيجة"))
            results(ids,source)
        }
        field.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
            override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
            override fun afterTextChanged(s:Editable?){field.removeCallbacks(lookup);field.postDelayed(lookup,200)}
        })
    }
    private fun results(ids:List<Int>,source:Int?,start:Int=0){
        val end=minOf(ids.size,start+12)
        for(i in start until end){
            val id=ids[i]
            val card=box()
            card.background=shape(0xff132c44.toInt())
            card.addView(label(ref(id)));card.addView(ayah(text(id)))
            card.setOnClickListener{when(source){null->open(id);-1->similar(id);else->compare(source,id)}}
            put(card)
        }
        if(end<ids.size)row("عرض المزيد"){body.removeViewAt(body.childCount-1);results(ids,source,end)}
    }
    private fun similar(id:Int){
        panel("المتشابهات · "+ref(id));put(ayah(text(id)))
        row("مقارنة بآية تختارها"){find(id)}
        val token=generation
        val status=label("جارٍ البحث…");put(status)
        task=worker.submit{
            val hits=library.matches(id)
            runOnUiThread{
                if(token==generation&&!isDestroyed){
                    status.text=ar(hits.size)+" نتيجة حسب تتابع الكلمات"
                    results(hits,id)
                }
            }
        }
    }
    private fun compare(a:Int,b:Int){
        panel("مقارنة الآيات")
        val words=listOf(text(a).split(' '),text(b).split(' '))
        val same=aligned(words[0],words[1])
        put(label(if(text(a)==text(b))"النصان متطابقان" else "التظليل يبيّن اختلاف الكلمات والضبط"))
        listOf(a,b).forEachIndexed{side,id->
            val s=SpannableString(text(id))
            var pos=0
            words[side].forEachIndexed{i,w->
                if(!same[side][i])s.setSpan(android.text.style.BackgroundColorSpan(if(side==0)0xff85461f.toInt() else jade),pos,pos+w.length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                pos+=w.length+1
            }
            put(ayah(s));row(ref(id)+" · فتح"){open(id)}
        }
        row("العودة إلى المتشابهات"){similar(a)}
        row("اختيار آية أخرى"){find(a)}
    }
    fun verse(id:Int){
        panel(ref(id));put(ayah(text(id)))
        val sections=topics()
        choices(sections){study(id,sections[it])}
        row("المتشابهات اللفظية"){similar(id)}
        row("المكتبة القرآنية"){catalog()}
        choices(listOf("الآية السابقة","مشاركة","الآية التالية")){n->
            if(n==1)launch(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text(id)+"\n"+ref(id)),"مشاركة الآية"))
            else if(id+n-1 in library.verses.indices)verse(id+n-1)
        }
        row("نسخ الآية"){
            getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(ref(id),text(id)))
            close()
        }
        val key="note$id"
        val note=input("ملاحظة اختيارية")
        note.setSingleLine(false);note.setText(pref.getString(key,""))
        row("حفظ في علاماتي"){pref.edit().putString(key,note.text.toString()).apply();close()}
        if(pref.contains(key))row("إزالة العلامة والملاحظة"){
            AlertDialog.Builder(this).setMessage("حذف العلامة وملاحظتها؟").setNegativeButton("إلغاء",null)
                .setPositiveButton("حذف"){_,_->pref.edit().remove(key).apply();close()}.show()
        }
    }
    private val knowledge by lazy { Knowledge(applicationContext) }
    private var studyBack:(()->Unit)?=null
    private val levels=listOf("مبتدئ","متوسط","متقدم")
    private val studySize get()=pref.getInt("study-size",19).coerceIn(15,32)
    private fun studyText(s:String)=label(s,studySize,Color.WHITE).apply{
        gravity=Gravity.START
        setLineSpacing(dp(6).toFloat(),1f)
        setTextIsSelectable(true)
        setPadding(dp(12),dp(10),dp(12),dp(10))
        background=shape(0xff10283a.toInt())
    }
    private fun choices(names:List<String>,current:Int=-1,choose:(Int)->Unit){
        val group=box(true)
        val scroll=HorizontalScrollView(this).apply{isHorizontalScrollBarEnabled=false}
        names.forEachIndexed{i,name->
            val v=button(name,14){choose(i)}.apply{
                setPadding(dp(14),dp(5),dp(14),dp(5))
                background=shape(if(i==current)jade else 0xff10293d.toInt(),18)
                setTextColor(if(i==current)Color.WHITE else gold)
            }
            group.addView(v,LinearLayout.LayoutParams(-2,-2).apply{marginEnd=dp(6)})
            if(i==current)v.post{scroll.scrollTo((v.left+v.right-scroll.width)/2,0)}
        }
        scroll.addView(group)
        put(scroll)
    }
    private fun textSizeBar(refresh:()->Unit){
        choices(listOf("تصغير","حجم الخط · "+ar(studySize),"تكبير")){n->
            pref.edit().putInt("study-size",if(n==1)19 else (studySize+(n-1)*2).coerceIn(15,32)).apply()
            refresh()
        }
    }
    private fun <T> fetch(read:()->T,show:(T)->Unit){
        val stamp=generation
        val progress=label("جارٍ فتح المحتوى…")
        put(progress)
        task=worker.submit{
            val result=runCatching(read)
            runOnUiThread{
                if(stamp==generation && !isDestroyed && !isFinishing){
                    body.removeView(progress)
                    result.fold(show){put(label("تعذر فتح الكتاب. تحقق من المساحة أو أعد استيراد المكتبة."))}
                }
            }
        }
    }
    private fun pickLibrary(){
        launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),true,84)
    }
    private fun manageLibrary(){
        panel("إدارة المكتبات")
        studyBack={settings()}
        put(label("المكتبة القرآنية",20))
        card("الكتب الأساسية","٧ كتب · مدمجة مع التطبيق",true){catalog()}
        val ready=knowledge.ready
        card("المكتبة الموسّعة",if(ready)"٧٤ كتابًا · فتح المكتبة" else "استيراد ملف المكتبة · ٢٨٧ م.ب",ready){
            if(ready)catalog() else pickLibrary()
        }
        if(ready){
            row("إعادة استيراد المكتبة"){pickLibrary()}
            row("إزالة المكتبة الموسّعة"){confirmRemove(false)}
        }
        put(label("المصاحف",20))
        card("القراءات العشر",if(shelf.ready)"٢٠ رواية · فتح" else "استيراد قاعدة القراءات",shelf.ready){
            if(shelf.ready)books() else pickReadings()
        }
        if(shelf.ready){
            row("إعادة استيراد القراءات"){pickReadings()}
            row("إزالة قاعدة القراءات"){confirmRemove(true)}
        }
        put(label("تُنسخ الملفات إلى مساحة التطبيق بعد التحقق منها. استخدم مرفقات الإصدار 0.0.2 فقط.",14,Color.WHITE))
        row("تفضيلات الدراسة"){studyPrefs()}
    }
    private fun confirmRemove(readings:Boolean){
        AlertDialog.Builder(this).setTitle(if(readings)"إزالة القراءات؟" else "إزالة المكتبة الموسّعة؟")
            .setMessage("تُحذف النسخة المستوردة فقط. يبقى الملف الأصلي وعلاماتك محفوظة.")
            .setNegativeButton("إلغاء",null).setPositiveButton("إزالة"){_,_->
                if(!(if(readings)shelf.remove() else knowledge.remove()))message("تعذرت الإزالة")
                manageLibrary()
            }.show()
    }
    private fun topics():List<String>{
        val order=pref.getString("topics","").orEmpty().split('|')
        return (order+knowledge.groups.keys).distinct().filter{it in knowledge.groups && !pref.getBoolean("hidden:"+it,false)}
    }
    private fun studyPrefs(){
        panel("تفضيلات الدراسة");studyBack={manageLibrary()}
        textSizeBar{studyPrefs()}
        put(label("المستوى المفضّل"))
        choices(levels,pref.getInt("level",0)){pref.edit().putInt("level",it).apply();studyPrefs()}
        put(label("اختر الكتاب من صفحة الآية لتثبيته تلقائيًا. اضغط على اسم القسم لتقديمه أو إخفائه.",15,Color.WHITE))
        val shown=topics()
        for(name in (shown+knowledge.groups.keys).distinct()){
            row(name+if(name in shown)"" else " · مخفي"){
                AlertDialog.Builder(this).setTitle(name).setItems(arrayOf("نقل إلى البداية","إخفاء","إظهار")){_,n->
                    val edit=pref.edit()
                    if(n==0)edit.putString("topics",(listOf(name)+shown).distinct().joinToString("|"))
                    if(n!=1||shown.size>1)edit.putBoolean("hidden:"+name,n==1)
                    edit.apply();studyPrefs()
                }.show()
            }
        }
    }
    private fun catalog(){
        panel("المكتبة القرآنية")
        val last=knowledge.books[pref.getString("lastBook","")]
        if(last!=null && knowledge.available(last))card("متابعة القراءة",last.title,true){readBook(last,pref.getInt("page:"+last.key,0)){catalog()}}
        choices(listOf("بحث عن كتاب","إدارة المكتبات","المصادر")){n->
            when(n){
                0->{
                    panel("بحث عن كتاب");studyBack={catalog()}
                    val q=input("اسم الكتاب أو المؤلف")
                    val matches=box()
                    put(matches)
                    fun lookup(){
                        matches.removeAllViews()
                        for(b in knowledge.books.values.filter{normalize(it.title+" "+it.author).contains(normalize(q.text.toString()))})
                            matches.addView(button(b.title+" · "+b.author){if(knowledge.available(b))readBook(b,pref.getInt("page:"+b.key,0)){catalog()} else pickLibrary()},-1,-2)
                    }
                    q.addTextChangedListener(object:TextWatcher{
                        override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
                        override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
                        override fun afterTextChanged(s:Editable?){lookup()}
                    })
                    lookup()
                }
                1->manageLibrary()
                else->{
                    panel("المصادر والتراخيص");studyBack={catalog()}
                    put(studyText(assets.open("knowledge/credits.txt").bufferedReader().use{it.readText()}))
                }
            }
        }
        put(label(if(knowledge.ready)"٨١ كتابًا · ١٦ مجالًا" else "٧ كتب مدمجة · ٧٤ كتابًا اختياريًا",16,Color.WHITE))
        for(name in topics()){
            val all=knowledge.groups.getValue(name)
            val count=all.count{knowledge.available(it)}
            card(name,if(count==0)"ضمن المكتبة الموسعة" else ar(count)+" من ٦ متاحة · "+all.first().title){subject(name)}
        }
    }
    private fun subject(name:String){
        panel(name);studyBack={catalog()}
        val books=knowledge.groups.getValue(name)
        for(level in levels.indices){
            put(label(levels[level],19))
            for(b in books.drop(2*level).take(2)){
                val ready=knowledge.available(b)
                card(b.title,b.author+" · "+if(b.core)"مدمج" else if(ready)"متاح" else "استيراد المكتبة",ready){
                    if(ready)readBook(b,pref.getInt("page:"+b.key,0)){subject(name)} else pickLibrary()
                }
            }
        }
    }
    private fun readBook(b:Reference,index:Int,back:()->Unit){
        val n=index.coerceIn(0,b.total-1)
        panel("قراءة الكتاب");studyBack=back
        put(label(b.title,20))
        put(label(b.author+" · مقطع "+ar(n+1)+" من "+ar(b.total),14,Color.WHITE))
        fun move(next:Int){if(next in 0 until b.total)readBook(b,next,back)}
        fun nav(){
            val line=box(true)
            line.flex(button("السابق"){move(n-1)})
            line.flex(button("الفهرس والبحث"){bookIndex(b,n,back)},2f)
            line.flex(button("التالي"){move(n+1)})
            line.background=shape(jade)
            put(line)
        }
        nav()
        textSizeBar{move(n)}
        fetch({knowledge.passage(b,n)}){part->
            pref.edit().putInt("page:"+b.key,n).putString("lastBook",b.key).apply()
            put(label(part.heading))
            put(studyText(part.body))
            nav()
            row("نسخ المقطع مع المرجع"){copyStudy(b,part.heading,part.body)}
            put(label(b.source,12,Color.WHITE).apply{setTextIsSelectable(true)})
        }
    }
    private fun copyStudy(b:Reference,title:String,value:String){
        getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(title,value+"\n"+b.title+" · "+b.author+" · "+title+"\n"+b.source))
    }
    private fun bookIndex(b:Reference,n:Int,back:()->Unit,term:String="",from:Int=0){
        panel("فهرس الكتاب");studyBack={readBook(b,n,back)}
        put(label(b.title))
        val q=input("كلمة أو رقم مقطع");q.setText(term)
        row("بحث أو انتقال"){
            val s=q.text.toString().trim()
            val pos=s.toIntOrNull()
            if(pos!=null && pos in 1..b.total)readBook(b,pos-1,back) else bookIndex(b,n,back,s)
        }
        fetch({knowledge.search(b,term,from)}){hits->
            if(hits.isEmpty())put(label("لا توجد نتائج أخرى"))
            for((pos,title) in hits)row(ar(pos+1)+" · "+title){readBook(b,pos,back)}
            if(hits.size==30 && hits.last().first<b.total-1)row("المزيد"){bookIndex(b,n,back,term,hits.last().first+1)}
        }
    }
    private fun study(id:Int,name:String,explicit:Int?=null,second:Int?=null){
        val list=knowledge.groups.getValue(name)
        val position=explicit ?: list.indexOfFirst{it.key==pref.getString("default:"+name,"") && knowledge.available(it)}.takeIf{it>=0}
            ?: (pref.getInt("level",0)*2).takeIf{knowledge.available(list[it])} ?: list.indexOfFirst{knowledge.available(it)}.coerceAtLeast(0)
        panel(ref(id));studyBack={verse(id)}
        put(ayah(text(id)))
        val names=topics()
        choices(names,names.indexOf(name)){study(id,names[it])}
        if(name=="المتشابهات")row("البحث عن المتشابهات ومقارنتها"){similar(id)}
        fun choose(compare:Boolean){
            val options=list.mapIndexed{i,b->levels[i/2]+" · "+b.title+if(knowledge.available(b))"" else " · استيراد"}.toTypedArray()
            AlertDialog.Builder(this).setTitle(if(compare)"مقارنة بكتاب آخر" else name).setItems(options){_,n->
                if(!knowledge.available(list[n]))pickLibrary()
                else if(compare)study(id,name,position,n)
                else{
                    pref.edit().putString("default:"+name,list[n].key).apply()
                    study(id,name,n)
                }
            }.show()
        }
        row(list[position].title+"  ▾"){choose(false)}
        choices(listOf("مقارنة كتابين","تصغير","تكبير","عودة للمصحف")){n->
            when(n){
                0->choose(true)
                3->close()
                else->{pref.edit().putInt("study-size",(studySize+if(n==1)-2 else 2).coerceIn(15,32)).apply();study(id,name,position,second)}
            }
        }
        val selected=listOfNotNull(position,second).distinct().map{list[it]}.filter{knowledge.available(it)}
        if(selected.isEmpty()){row("استيراد المكتبة الموسّعة"){pickLibrary()};return}
        val sura=library.verses[id].getInt(0)
        fetch({
            val detail=when(name){
                "النحو والصرف"->knowledge.morph(id)
                "التجويد"->tajweedRules(id)
                "الوقف والابتداء"->stopSigns(id)
                else->""
            }
            detail to selected.map{b->
                val matches=knowledge.linked(b,id)
                Triple(b,matches.isEmpty(),matches.ifEmpty{knowledge.linked(b,-sura)})
            }
        }){(detail,entries)->
            if(detail.isNotEmpty()){
                put(studyText(detail))
                if(name=="النحو والصرف")put(label("تحليل المقاطع · Quranic Arabic Corpus · corpus.quran.com",13))
            }
            for((b,general,parts) in entries){
                put(label(b.title+" · "+b.author,17))
                if(general)put(label(if(parts.isEmpty())"لا يوجد نص مفهرس لهذه الآية. يمكنك البحث في الكتاب." else "من باب السورة · ليس خاصًا بهذه الآية",14,Color.WHITE))
                if(parts.isNotEmpty()){
                    put(label(parts.first().heading,14))
                    val value=if(general)parts.first().body else parts.joinToString(""){it.body}
                    put(studyText(value))
                    row("نسخ مع المرجع"){copyStudy(b,parts.first().heading,value)}
                }
                val start=parts.firstOrNull()?.n?:0
                row("تصفح الكتاب"){readBook(b,start){study(id,name,position,second)}}
                put(label(b.source,12,Color.WHITE))
            }
        }
    }
    private fun stopSigns(id:Int):String{
        val signs=mapOf('ۖ' to "الوصل أولى",'ۗ' to "الوقف أولى",'ۘ' to "وقف لازم",'ۙ' to "لا تقف هنا",'ۚ' to "وقف جائز",'ۛ' to "تعانق الوقف · قف على أحد الموضعين")
        return text(id).filter{it in signs}.map{it.toString()+"   "+signs[it]}.joinToString("\n")
    }
    private fun tajweedRules(id:Int):String{
        val labels=mapOf("ham_wasl" to "همزة وصل","laam_shamsiyah" to "لام شمسية","slnt" to "حرف غير منطوق",
            "madda_normal" to "مد طبيعي","madda_permissible" to "مد جائز","madda_obligatory" to "مد واجب",
            "madda_necessary" to "مد لازم","ghunnah" to "غنة","ikhafa" to "إخفاء","ikhafa_shafawi" to "إخفاء شفوي",
            "iqlab" to "إقلاب","idgham_ghunnah" to "إدغام بغنة","idgham_wo_ghunnah" to "إدغام بغير غنة",
            "idgham_shafawi" to "إدغام شفوي","idgham_mutajanisayn" to "إدغام متجانسين","idgham_mutaqaribayn" to "إدغام متقاربين","qalaqah" to "قلقلة")
        return rule.findAll(marked.getString(id)).mapNotNull{m->labels[m.groupValues[2]]?.let{m.groupValues[3]+"   ·   "+it}}.joinToString("\n")
    }

    private fun bookmarks(){
        panel("علاماتي")
        for(i in library.verses.indices)if(pref.contains("note$i")){
            row(ref(i)+"  "+pref.getString("note$i","")){open(i)}
            put(button("تعديل الملاحظة"){verse(i)})
        }
        if(body.childCount==0)put(label("اضغط مطولًا على آية لحفظها هنا."))
    }

    private val shelf by lazy { Shelf(this) }
    private val marked by lazy { assets.open("tajweed.json").bufferedReader().use{org.json.JSONArray(it.readText())} }
    private val rule=Regex("<(tajweed|span) class=([a-z_]+)>(.*?)</(tajweed|span)>")
    private fun coloredPage():View{
        val list=box()
        val scroll=ScrollView(this).apply{
            background=shape(if(night)navy else 0xfffff9eb.toInt())
            addView(list,-1,-2)
        }
        val ink=if(night)Color.WHITE else Color.BLACK
        list.addView(label("آيات كاملة · المد بالأحمر والقلقلة بالأزرق والغنة والإدغام والإخفاء والإقلاب بالأخضر",13,ink))
        val ids=linkedSetOf<Int>()
        val lines=layout.pages.getJSONArray(page)
        for(i in 0 until lines.length()){
            val line=lines.getJSONArray(i)
            if(line.getInt(0)<0)continue
            val words=line.getJSONArray(1)
            for(j in 0 until words.length())ids.add(words.getJSONArray(j).getInt(0))
        }
        val raw=worker.submit<List<String>>{ids.map{marked.getString(it)}}
        task=worker.submit{
            val texts=raw.get()
            runOnUiThread{
                if(!scroll.isAttachedToWindow)return@runOnUiThread
                ids.forEachIndexed{index,id->
                    val v=library.verses[id]
                    if(v.getInt(2)==1)list.addView(label("سورة "+v.getString(1),18,ink))
                    val s=texts[index]
                    val text=SpannableStringBuilder()
                    var start=0
                    for(m in rule.findAll(s)){
                        text.append(s.substring(start,m.range.first))
                        val name=m.groupValues[2]
                        val color=when{
                            name.startsWith("madda")->if(night)"#ff9191" else "#bf1734"
                            name=="qalaqah"->if(night)"#8bcaff" else "#124ecc"
                            name in listOf("ham_wasl","laam_shamsiyah","slnt","end")->if(night)"#bdc3ce" else "#646464"
                            else->if(night)"#62deb7" else "#007254"
                        }
                        text.append(m.groupValues[3],android.text.style.ForegroundColorSpan(Color.parseColor(color)),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        start=m.range.last+1
                    }
                    text.append(s.substring(start))
                    list.addView(label(text,26*pref.getInt("zoom",100)/100,ink).apply{
                        typeface=uth;setLineSpacing(dp(5).toFloat(),1f)
                        setOnLongClickListener{verse(id);true}
                        setOnClickListener{toggleTools()}
                    },-1,-2)
                }
            }
        }
        return scroll
    }

    private fun card(title:String,detail:String,active:Boolean=false,action:()->Unit){
        val item=box(true)
        item.background=shape(if(active)jade else 0xff112d40.toInt(),18)
        item.setPadding(dp(12),dp(10),dp(12),dp(10))
        item.addView(label(if(active)"✓" else "۞",22).apply{background=shape(navy,7)},dp(40),dp(52))
        val info=box()
        info.addView(label(title,17,Color.WHITE).apply{gravity=Gravity.START},-1,-2)
        info.addView(label(detail,13).apply{gravity=Gravity.START},-1,-2)
        item.addView(info,LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(10)})
        item.addView(label("‹",22))
        item.isFocusable=true
        item.setOnClickListener{action()}
        put(item)
    }

    private fun books(){
        panel("مكتبة المصاحف")
        row("المكتبة القرآنية · تصفح الكتب"){catalog()}
        if(packs.lite){
            put(label("نزّل حزمة الطبعة ثم اختر ملف ZIP كما هو. بعد الاستيراد تعمل القراءة دون اتصال.",15,Color.WHITE))
            row("استيراد حزمة مصحف من الجهاز"){
                launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),true,82)
            }
        }
        put(label("حفص عن عاصم · طبعات تفاعلية",19))
        for(i in listOf(1,2,3,0)){
            val title=editions[i]
            val detail=if(i==0)"٥٢١ صفحة · تنسيق تقريبي" else "٦٠٤ صفحات"
            if(packs.ready(i)){
                val active=::layout.isInitialized && i==layout.book
                card(title,detail+if(active)" · قيد القراءة" else " · متاح",active){
                    if(active)close() else load(i,1,if(::layout.isInitialized)anchor() else -1)
                }
            }else{
                row("تحميل "+title+" · "+detail){
                    val link="https://github.com/Abdulrahman3M/Masahif-Al-Quran-Al-Karim/releases/download/v0.0.1-alpha08/"+packs.name(i)
                    launch(Intent(Intent.ACTION_VIEW,Uri.parse(link)))
                }
            }
        }
        put(label("يتبع الشمرلي فهرس الصفحات المصري بخط عثماني بديل. عند تبديل الطبعة ينتقل القارئ إلى موضع الآية.",14,Color.WHITE))
        val readers=listOf(
            listOf("نافع المدني","قالون","ورش","01/Qalown1.pdf","01/Warsh-Azraq.pdf"),
            listOf("ابن كثير المكي","البزي","قنبل","02/Albazi.pdf","02/Qanbl.pdf"),
            listOf("أبو عمرو البصري","الدوري","السوسي","03/Dori-Amroo1.pdf","03/Alsosi.pdf"),
            listOf("ابن عامر الشامي","هشام","ابن ذكوان","04/Hisham.pdf","04/ebn-thkwan.pdf"),
            listOf("عاصم الكوفي","شعبة","حفص","05/Shouba.pdf","05/Hafs.pdf"),
            listOf("حمزة الكوفي","خلف","خلاد","06/Khalf1.pdf","06/Khallad1.pdf"),
            listOf("الكسائي","أبو الحارث","الدوري","07/Laith1.pdf","07/Dori-kesa'ai1.pdf"),
            listOf("أبو جعفر المدني","ابن وردان","ابن جماز","08/ebn-wardan.pdf","08/ebn-jamaz.pdf"),
            listOf("يعقوب الحضرمي","رويس","روح","09/Roias.pdf","09/Raoh.pdf"),
            listOf("خلف العاشر","إسحاق","إدريس","10/Es7aq.pdf","10/Idrees1.pdf")
        )
        val scans=linkedMapOf(
            "المطبعة الأميرية المصرية" to "https://www.assabile.com/media/pdf-mushaf/mushaf-amiri-hafs/mushaf-amiri-hafs.pdf",
            "الباكستاني · ١٥ سطرًا" to "https://www.assabile.com/media/pdf-mushaf/indopak-15-lignes/indopak-15-lignes.pdf",
            "الباكستاني · تجويد ملوّن" to "https://archive.org/download/alquran16linescolourtajwidiwithcontents/Al%20Quran%20-%2016%20Lines%20Colour%20Tajwidi%20%28With%20Contents%29.pdf"
        )
        put(label("الطبعات المصوّرة",19))
        scans.entries.forEachIndexed{i,entry->
            card(entry.key,"مدمج · عرض أصلي أو رمادي"){
                shelf.view(entry.key,-i-1,entry.value.substringAfterLast('/'))
            }
        }
        put(label("القراءات العشر · السلسلة الفراتية",19))
        if(!shelf.ready){
            card("استيراد الروايات العشرين","اختر ملف SQLite من جهازك"){pickReadings()}
        }else{
            readers.forEachIndexed{i,r->
                card(r[0],r[1]+"   •   "+r[2],true){
                    AlertDialog.Builder(this).setTitle(r[0]).setItems(arrayOf(r[1],r[2])){_,n->
                        shelf.view(r[n+1]+" عن "+r[0],2*i+n,r[n+3].substringAfterLast('/'))
                    }.show()
                }
            }
        }
        row("فتح ملف محفوظ"){launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf"),true)}
    }
    private fun launch(intent:Intent,pick:Boolean=false,code:Int=81){
        try{if(pick)startActivityForResult(intent,code) else startActivity(intent)}
        catch(e:ActivityNotFoundException){message("لا يوجد تطبيق مناسب للفتح")}
        catch(e:SecurityException){message("تعذر الوصول إلى الملف")}
    }
    override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        val uri=data?.data?:return
        if(result!=RESULT_OK||uri.scheme!="content"||uri.authority.isNullOrBlank())return
        if(request==84 && !busy){
            busy=true
            val status=label("جارٍ التحقق من المكتبة…").apply{setBackgroundColor(navy);isClickable=true}
            root.addView(status)
            worker.submit{
                val ok=runCatching{knowledge.install(uri){percent->runOnUiThread{status.text="استيراد المكتبة · "+ar(percent)+"٪"}}}.isSuccess
                runOnUiThread{
                    if(!isDestroyed && !isFinishing){
                        busy=false;root.removeView(status)
                        if(ok)catalog() else message("تعذّر الاستيراد. تحقق من ملف المكتبة والمساحة المتاحة.")
                    }
                }
            }
            return
        }
        if(request==83 && !busy){
            busy=true
            val progress=label("جارٍ نسخ قاعدة الروايات والتحقق منها…").apply{setBackgroundColor(navy);isClickable=true}
            root.addView(progress)
            shelf.install(uri,{progress.text="جارٍ استيراد القراءات العشر · "+ar(it)+"٪"}){ok->
                busy=false;root.removeView(progress)
                if(ok)books() else message("تعذر الاستيراد. اختر قاعدة هذا الإصدار وتأكد من مساحة التخزين.")
            }
            return
        }
        if(request==82 && packs.lite && !busy){
            busy=true
            val progress=label("جارٍ التحقق من الحزمة وتثبيتها…").apply{setBackgroundColor(navy);isClickable=true}
            root.addView(progress)
            worker.submit{
                val book=runCatching{packs.install(uri)}.getOrNull()
                runOnUiThread{
                    if(!isDestroyed && !isFinishing){
                        root.removeView(progress);busy=false
                        if(book==null)message("تعذر الاستيراد. اختر حزمة الإصدار الأصلية وتأكد من المساحة المتاحة.")
                        else load(book,1,if(::layout.isInitialized)anchor() else -1)
                    }
                }
            }
            return
        }
        if(request!=81)return
        launch(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
    private fun toggle(key:String,default:Boolean){
        pref.edit().putBoolean(key,!pref.getBoolean(key,default)).apply()
    }
    private var settingsChild=false
    private fun backPanel(){when{studyBack!=null->studyBack?.invoke();settingsChild->settings();!::layout.isInitialized->finish();else->close()}}
    private enum class Section(val title:String,val detail:String,val icon:Int){
        READING("الخط والقراءة","حجم الخط، الهوامش وأدوات القراءة",3),
        APPEARANCE("المظهر والألوان","الوضع الليلي، الورق والحبر والزخارف",11),
        HIGHLIGHT("تلوين الكلمات","لفظ الجلالة، صيغ ربّ وأرقام الآيات",6),
        GUIDE("دليل القراءة","التنقل والتسميع وحفظ العلامات",0),
        ABOUT("عن التطبيق","الإصدار ومصادر المصاحف",13)
    }
    private fun pickReadings(){
        launch(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),true,83)
    }
    private fun settings(){
        panel("الإعدادات")
        put(label("مصاحف القرآن الكريم",22))
        put(label(editions[layout.book]+"   ·   الصفحة "+ar(page),14,Color.WHITE))
        card("إدارة المكتبات","المكتبة القرآنية والقراءات وتفضيلات الدراسة"){manageLibrary()}
        card("القراءات العشر",if(shelf.ready)"٢٠ رواية · فتح المكتبة" else "استيراد قاعدة SQLite من الجهاز",shelf.ready){
            if(shelf.ready)books() else pickReadings()
        }
        for(section in Section.values()){
            val card=box(true)
            card.background=shape(0xff102e40.toInt(),18)
            card.setPadding(dp(10),dp(14),dp(10),dp(14))
            val badge=ImageView(this).apply{
                setImageResource(resources.getIdentifier("m"+section.icon,"drawable",packageName))
                setColorFilter(gold)
                background=shape(jade,16)
                setPadding(dp(9),dp(9),dp(9),dp(9))
            }
            card.addView(badge,dp(46),dp(46))
            val copy=box()
            copy.setPadding(dp(8),0,dp(8),0)
            copy.addView(label(section.title,18).apply{gravity=Gravity.START},-1,-2)
            copy.addView(label(section.detail,13,0xffc9dce5.toInt()).apply{gravity=Gravity.START},-1,-2)
            card.addView(copy,LinearLayout.LayoutParams(0,-2,1f))
            card.addView(label("‹",26))
            card.isFocusable=true
            card.setOnClickListener{sectionPage(section)}
            put(card)
        }
        row("استعادة المظهر الافتراضي"){
            AlertDialog.Builder(this).setMessage("استعادة الخط والألوان وإعدادات القراءة؟ سيبقى موضعك وعلاماتك محفوظين.")
                .setNegativeButton("إلغاء",null).setPositiveButton("استعادة"){_,_->
                    val edit=pref.edit()
                    for(k in listOf("night","show","frame","margin","zoom","allah","rab","rahman","numbers","tajweed","paper","ink","red"))edit.remove(k)
                    edit.apply();display();settings()
                }.show()
        }
    }
    private fun sectionPage(section:Section,offset:Int=0){
        panel(section.title)
        settingsChild=true
        if(section==Section.ABOUT){
            put(label("مصاحف القرآن الكريم",24))
            put(label("مكتبتك القرآنية بين يديك"))
            put(label("الإصدار 0.0.2  ·  بناء ١٠",15,Color.WHITE))
            put(label("سبع طبعات مدمجة دون اتصال. تدعم الطبعات الأربع التفاعلية البحث ومراجعة الحفظ. توزيع سطور الشمرلي تقريبي.",16,Color.WHITE))
            put(label("المصادر والحقوق",18))
            put(label("بيانات القراءة والبحث من Quran.com وQUL ومصادر طبعات المدينة. نص النسخ من Risan Quran JSON بترخيص CC BY 4.0. الطبعة الأميرية والباكستانية من السبيل، والنسخة الملوّنة من أرشيف الإنترنت. الروايات العشرون من السلسلة الفراتية، بحر القراءات. مطابقة الطبعات قيد المراجعة.",15,Color.WHITE))
            return
        }
        if(section==Section.GUIDE){
            put(label("التنقل",19))
            put(label("المس وسط الصفحة لإظهار الأدوات أو إخفائها. المس الحافة اليسرى للتقدم واليمنى للرجوع. عند التكبير اسحب لتحريك الصفحة.",16,Color.WHITE))
            put(label("الحفظ والمراجعة",19))
            put(label("اضغط مطولًا على آية لحفظ علامة أو مقارنة المتشابهات. في التسميع المس الآية لكشفها ثم المسها مرة أخرى لإخفائها.",16,Color.WHITE))
            return
        }
        val scroll=body.parent as ScrollView
        fun refresh(){
            val y=scroll.scrollY
            display()
            sectionPage(section,y)
        }
        val sample=Folio(this,true)
        sample.contentDescription="معاينة ورق المصحف والحبر والتلوين"
        val screen=sheet as LinearLayout
        screen.getChildAt(1).layoutParams=LinearLayout.LayoutParams(-1,0,1f)
        screen.addView(sample,1,LinearLayout.LayoutParams(-1,dp(78)).apply{
            setMargins(dp(14),0,dp(14),dp(6))
        })
        fun option(title:String,key:String,default:Boolean=true){
            val control=Switch(this).apply{
                text=title
                typeface=ui
                textSize=16f
                setTextColor(Color.WHITE)
                background=shape(jade)
                minHeight=dp(52)
                setPadding(dp(12),dp(6),dp(12),dp(6))
                isChecked=pref.getBoolean(key,default)
                setOnCheckedChangeListener{_,checked->
                    pref.edit().putBoolean(key,checked).apply()
                    refresh()
                }
            }
            put(control)
        }
        fun palette(title:String,key:String,vararg values:String){
            put(label(title))
            val chosen=pref.getInt(key,Color.parseColor(if(key=="ink")values.first() else values[1]))
            for(group in values.toList().chunked(5)){
                val choices=box(true)
                for(value in group){
                    val color=Color.parseColor(value)
                    val choice=button(if(chosen==color)"✓" else "",21){
                        pref.edit().putInt(key,color).putBoolean("night",false).apply()
                        refresh()
                    }
                    choice.isSelected=chosen==color
                    choice.setTextColor(if(Color.luminance(color)>.45f)navy else Color.WHITE)
                    choice.background=shape(color,22)
                    choice.contentDescription="$title $value"
                    choices.addView(choice,LinearLayout.LayoutParams(0,dp(46),1f).apply{
                        setMargins(dp(3),0,dp(3),0)
                    })
                }
                body.addView(choices,-1,dp(52))
            }
        }
        if(section==Section.READING){
            val level=pref.getInt("zoom",100).coerceIn(80,160)
            val value=label("حجم الخط · "+ar(level)+"٪",19)
            put(value)
            val slider=SeekBar(this).apply{
                max=16
                progress=(level-80)/5
                contentDescription="حجم الخط"
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                    override fun onProgressChanged(bar:SeekBar,n:Int,user:Boolean){
                        val percent=80+n*5
                        pref.edit().putInt("zoom",percent).apply()
                        value.text="حجم الخط · "+ar(percent)+"٪"
                        sample.invalidate()
                        if(user && !bar.isPressed)root.getChildAt(0)?.let{it.requestLayout();it.invalidate()}
                    }
                    override fun onStartTrackingTouch(bar:SeekBar){}
                    override fun onStopTrackingTouch(bar:SeekBar){refresh()}
                })
            }
            body.addView(slider,-1,dp(52))
            put(label("عند التكبير، اسحب لتحريك الصفحة والمس الحواف للتنقل.",14,Color.WHITE))
            row("الحجم الأصلي · ١٠٠٪"){pref.edit().remove("zoom").apply();refresh()}
            option("إظهار الأدوات عند الفتح","show")
        row("هوامش الصفحة · "+ar(pref.getInt("margin",12))){
            val sizes=intArrayOf(5,12,22)
            AlertDialog.Builder(this).setTitle("هوامش الصفحة")
                .setSingleChoiceItems(arrayOf("ضيقة","متوسطة","واسعة"),sizes.indexOf(pref.getInt("margin",12))){dialog,i->
                    pref.edit().putInt("margin",sizes[i]).apply()
                    dialog.dismiss()
                    refresh()
                }.show()
        }

        }else if(section==Section.APPEARANCE){
            option("الوضع الليلي","night",false)
            option("إظهار الإطار والزخارف","frame")
        put(label("ألوان القراءة النهارية",19))
        if(night)put(label("اختيار لون يعيدك إلى الوضع النهاري لمعاينته.",14))
        palette("ورق المصحف","paper","#ffebc7","#fff9eb","#f8efd8","#fffdf7","#eaf3e9","#f3f0ea","#ffffff")
        palette("لون الحبر","ink","#21180f","#201b13","#000000","#153a33","#26324a","#503b2d","#392337","#10274a","#15443e")

        }else{
        put(label("تلوين الكلمات",19))
        row("أبيض وأسود"){
            pref.edit().putBoolean("night",false).putBoolean("tajweed",false).putInt("ink",Color.BLACK).putInt("paper",Color.WHITE)
                .putBoolean("allah",false).putBoolean("rab",false).putBoolean("rahman",false).putBoolean("numbers",false).apply()
            refresh()
        }
        option("تجويد المدينة · آيات كاملة","tajweed",false)
        option("لفظ الجلالة واللهم","allah")
        option("صيغ ربّ","rab")
        option("الرحمن والرحيم","rahman",false)
        option("أرقام الآيات بالذهبي","numbers")
        put(label("التلوين آلي بحسب اللفظ وقد يختلف المعنى باختلاف السياق.",13))
        palette("لون لفظ الجلالة والكلمات المميّزة","red","#ac2332","#bd2836","#a21218","#087456","#7b4592","#214faf","#984700","#006552","#6a338c")

        }
        scroll.post{scroll.scrollTo(0,offset)}
    }
}
