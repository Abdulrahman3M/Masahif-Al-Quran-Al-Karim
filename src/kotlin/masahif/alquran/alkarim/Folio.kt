package masahif.alquran.alkarim

import android.graphics.*
import android.view.*
import masahif.alquran.alkarim.render.WordOutlines
import org.json.JSONArray
import kotlin.math.*

const val gold=0xffedc77b.toInt()
const val navy=0xff08192d.toInt()
const val jade=0xff06454b.toInt()

class Sky(context:android.content.Context):android.widget.FrameLayout(context){
    private val pen=Paint(1)
    init {setWillNotDraw(false);setBackgroundColor(navy)}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat()
        pen.color=gold
        pen.strokeWidth=1.3f
        pen.style=Paint.Style.STROKE
        pen.alpha=90
        for(r in listOf(.21f,.23f,.26f,.34f,.52f)){
            c.drawCircle(w,0f,w*r,pen)
            c.drawCircle(0f,height.toFloat(),w*r,pen)
        }
        pen.style=Paint.Style.FILL
        val random=java.util.Random(42)
        repeat(200){
            val x=random.nextFloat()*w
            val y=random.nextFloat()*height
            pen.alpha=60+random.nextInt(150)
            c.drawCircle(x,y,w*.0017f,pen)
            if(it%12==0){
                c.drawLine(x-w*.009f,y,x+w*.009f,y,pen)
                c.drawLine(x,y-w*.013f,x,y+w*.013f,pen)
            }
        }
    }
}

class Folio(val host:Reader,private val preview:Boolean=false):View(host){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val hits=ArrayList<Pair<RectF,Int>>()
    private val normal=WordOutlines()
    private val opening=WordOutlines()
    private val pref=host.pref
    private val ink get()=if(host.night)0xfff6eacf.toInt() else pref.getInt("ink",0xff21180f.toInt())
    private val trim get()=if(host.night)gold else 0xff94611e.toInt()
    private val zoom get()=pref.getInt("zoom",100).coerceIn(80,160)/100f
    private var panX=0f
    private var panY=0f
    private fun local(value:Float,extent:Int,pan:Float)=(value-extent/2f-pan)/zoom+extent/2f
    private val gesture=GestureDetector(context,object:GestureDetector.SimpleOnGestureListener(){
        override fun onDown(e:MotionEvent)=true
        fun hit(e:MotionEvent)=hits.firstOrNull{it.first.contains(local(e.x,width,panX),local(e.y,height,panY))}?.second
        override fun onLongPress(e:MotionEvent){if(!host.practice)hit(e)?.let{host.verse(it)}}
        override fun onSingleTapUp(e:MotionEvent):Boolean{
            val id=hit(e)
            when{
                host.practice && id!=null -> {if(!host.revealed.add(id))host.revealed.remove(id);invalidate()}
                e.x<width*.08f -> host.go(host.page+1)
                e.x>width*.92f -> host.go(host.page-1)
                else -> host.toggleTools()
            }
            return true
        }
        override fun onScroll(a:MotionEvent?,b:MotionEvent,dx:Float,dy:Float):Boolean{
            if(zoom<=1f)return false
            val x=width*(zoom-1)/2
            val y=height*(zoom-1)/2
            panX=(panX-dx).coerceIn(-x,x)
            panY=(panY-dy).coerceIn(-y,y)
            invalidate()
            return true
        }
        override fun onFling(a:MotionEvent?,b:MotionEvent,vx:Float,vy:Float):Boolean{
            if(zoom>1f||a==null||abs(vx)<abs(vy)||abs(b.x-a.x)<width*.1f)return false
            host.go(host.page+if(b.x>a.x)1 else -1)
            return true
        }
    })
    override fun onTouchEvent(e:MotionEvent)=!preview && gesture.onTouchEvent(e)
    private fun flower(c:Canvas,x:Float,y:Float,r:Float){
        c.save()
        c.translate(x,y)
        p.color=trim
        repeat(8){c.drawOval(-r*.22f,-r,r*.22f,0f,p);c.rotate(45f)}
        p.color=jade
        c.drawCircle(0f,0f,r*.48f,p)
        p.color=gold
        c.drawCircle(0f,0f,r*.21f,p)
        c.restore()
    }
    override fun onDraw(c:Canvas){
        val w=width.toFloat()
        val h=height.toFloat()
        if(w<1||h<1)return
        if(!preview){
            if(zoom<1f){p.color=if(host.night)0xff14283a.toInt() else pref.getInt("paper",0xfffff9eb.toInt());c.drawColor(p.color)}
            c.translate(panX,panY)
            c.scale(zoom,zoom,w/2,h/2)
        }
        val page=host.page
        val layout=host.layout
        val rows=layout.pages.getJSONArray(page)
        hits.clear()
        p.style=Paint.Style.FILL
        p.color=if(host.night)0xff14283a.toInt() else pref.getInt("paper",0xfffff9eb.toInt())
        val radius=min(w,h)*.035f
        c.drawRoundRect(0f,0f,w,h,radius,radius,p)
        if(pref.getBoolean("frame",true)){
            p.style=Paint.Style.STROKE
            p.strokeWidth=max(1f,w*.002f)
            p.color=trim
            for(d in listOf(w*.009f,w*.016f))c.drawRoundRect(d,d,w-d,h-d,radius,radius,p)
            p.style=Paint.Style.FILL
            for(x in listOf(.04f*w,.96f*w))for(y in listOf(radius*1.5f,h-radius*1.5f))
                flower(c,x,y,radius*.78f)
        }
        val span=w-2*max(w*.033f,host.dp(pref.getInt("margin",12).coerceIn(5,22)).toFloat())
        if(preview){
            val first=layout.pages.getJSONArray(1).getJSONArray(1).getJSONArray(1)
            line(c,first,true,true,span,h*.54f*zoom,h/2)
            return
        }
        val dy=min((h-radius*3)/rows.length(),span*.18f)
        val top=(h-dy*rows.length())/2
        for(i in 0 until rows.length()){
            val row=rows.getJSONArray(i)
            val cy=top+(i+.5f)*dy
            val mode=row.getInt(0)
            if(mode == -1){
                p.color=jade
                c.drawRoundRect(.14f*w,cy-dy*.43f,.86f*w,cy+dy*.43f,dy*.25f,dy*.25f,p)
                flower(c,.17f*w,cy,dy*.2f)
                flower(c,.83f*w,cy,dy*.2f)
                p.color=gold
                p.typeface=host.uth
                p.textAlign=Paint.Align.CENTER
                p.textSize=min(dy*.58f,w*.058f)
                c.drawText("سورة "+host.library.names[row.getInt(1)],w/2,cy-(p.ascent()+p.descent())/2,p)
            }else{
                val openingLine=mode == -2
                val words=if(openingLine)layout.pages.getJSONArray(1).getJSONArray(1).getJSONArray(1) else row.getJSONArray(1)
                line(c,words,openingLine,mode!=0,span,dy,cy)
            }
        }
    }
    private fun line(c:Canvas,words:JSONArray,basmala:Boolean,center:Boolean,span:Float,dy:Float,cy:Float){
        val book=host.layout.book
        val arabic=book==0||book==3
        val face=if(basmala)host.firstFont else host.currentFont
        val outlines=if(book==2){if(basmala)opening else normal}else null
        outlines?.select(face)
        p.textAlign=Paint.Align.LEFT
        p.typeface=face
        p.textSize=100f
        val count=words.length()-if(basmala)1 else 0
        val widths=FloatArray(count)
        fun advance(s:String,k:Int)=outlines?.width(s,k)?:p.measureText(s,k,k+1)
        for(i in widths.indices){
            val word=words.getJSONArray(i)
            val text=word.getString(2)
            if(arabic) widths[i]=if(word.getInt(1)==4)89f else p.measureText(text)
            else for(k in text.indices)widths[i]+=advance(text,k)
        }
        val sum=widths.sum()
        if(sum<=0)return
        val size=min(dy*(if(arabic).65f else .73f),span/(if(preview)7f else if(host.page<3)10f else 14f))
        val gap=when{!arabic->0f;center->16f;else->((span*100/size-sum)/max(1,count-1)).coerceIn(8f,40f)}
        val total=sum+gap*(count-1)
        val sx=min(span/total,when{center->size/100;arabic->size*.0114f;else->Float.MAX_VALUE})
        val sy=if(arabic)size/100 else min(sx,dy*.0073f)
        var x=total/2
        c.save()
        c.translate(width/2f,cy+sy*28)
        c.scale(sx,sy)
        for(i in widths.indices){
            val word=words.getJSONArray(i)
            val id=word.getInt(0)
            val kind=word.getInt(1)
            val text=word.getString(2)
            val right=x
            x-=widths[i]
            val special=when(kind){
                1->pref.getBoolean("allah",true)
                2->pref.getBoolean("rab",true)
                3->pref.getBoolean("rahman",false)
                else->false
            }
            if(!basmala){
                hits.add(RectF(width/2f+x*sx,cy-dy/2,width/2f+right*sx,cy+dy/2) to id)
                if(id==host.selected){p.color=0x4492bfce;c.drawRoundRect(x,-95f,right,40f,9f,9f,p)}
            }
            p.color=when{
                kind==4 && pref.getBoolean("numbers",true)->trim
                special->if(host.night)0xffff9797.toInt() else pref.getInt("red",0xffbd2836.toInt())
                else->ink
            }
            when{
                host.practice&&!basmala&&kind!=4&&id !in host.revealed->{
                    p.color=0x608899aa;c.drawRoundRect(x,-22f,right,-6f,8f,8f,p)
                }
                arabic&&kind==4->{
                    p.style=Paint.Style.STROKE;p.strokeWidth=2f
                    c.drawCircle(x+44,-26f,39f,p);c.drawCircle(x+44,-26f,34f,p)
                    p.style=Paint.Style.FILL;p.textAlign=Paint.Align.CENTER
                    p.typeface=Typeface.DEFAULT_BOLD;p.textSize=40f
                    c.drawText(text,x+44,-26f-(p.ascent()+p.descent())/2,p)
                    p.textAlign=Paint.Align.LEFT;p.typeface=face;p.textSize=100f
                }
                arabic->c.drawText(text,x,0f,p)
                else->{
                    var cursor=right
                    for(k in text.indices){
                        cursor-=advance(text,k)
                        if(outlines!=null)outlines.draw(c,p,text,k,cursor)
                        else c.drawText(text,k,k+1,cursor,0f,p)
                    }
                }
            }
            x-=gap
        }
        c.restore()
    }
}