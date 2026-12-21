package masahif.alquran.alkarim

import android.app.*
import android.database.sqlite.SQLiteDatabase
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.view.*
import android.widget.*
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

class Shelf(private val host:Reader){
    private val work=Executors.newSingleThreadExecutor()
    private val database get()=File(host.filesDir,"readings09.sqlite")
    val ready get()=database.isFile
    fun remove()=database.delete()
    fun stop(){work.shutdownNow()}

    fun install(uri:Uri,progress:(Int)->Unit,done:(Boolean)->Unit){
        work.submit{
            val temp=File(host.filesDir,"import-"+java.util.UUID.randomUUID())
            val ok=try{
                val metadata=host.assets.open("readings.txt").bufferedReader().use{it.readText().trim().split(" ")}
                val size=metadata[0].toLong()
                check(temp.parentFile!!.usableSpace>size+16_000_000)
                val digest=MessageDigest.getInstance("SHA-256")
                var total=0L
                var last=-1
                requireNotNull(host.contentResolver.openInputStream(uri)).use{input->
                    temp.outputStream().buffered().use{output->
                        val buffer=ByteArray(262144)
                        while(true){
                            check(!Thread.currentThread().isInterrupted)
                            val n=input.read(buffer)
                            if(n<0)break
                            total+=n
                            check(total<=size)
                            digest.update(buffer,0,n)
                            output.write(buffer,0,n)
                            val percent=(total*100/size).toInt()
                            if(percent!=last){
                                last=percent
                                host.runOnUiThread{if(!host.isDestroyed)progress(percent)}
                            }
                        }
                    }
                }
                check(total==size && digest.digest().joinToString(""){"%02x".format(java.util.Locale.ROOT,it)}==metadata[1])
                readDb(temp){db->
                    db.rawQuery("SELECT count(*) FROM books",null).use{check(it.moveToFirst() && it.getInt(0)==20)}
                }
                temp.renameTo(database)
            }catch(e:Exception){false}finally{temp.delete()}
            host.runOnUiThread{if(!host.isDestroyed && !host.isFinishing)done(ok)}
        }
    }

    private fun <T> readDb(file:File,action:(SQLiteDatabase)->T):T =
        SQLiteDatabase.openDatabase(file.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use(action)

    private fun readPage(book:Int,request:Int):Pair<Int,Bitmap>{
        if(book>=0)return readDb(database){db->
            val count=db.rawQuery("SELECT pages FROM books WHERE id=?",arrayOf(book.toString())).use{
                check(it.moveToFirst());it.getInt(0)
            }
            db.rawQuery("SELECT image FROM pages WHERE book=? AND page=?",arrayOf(book.toString(),request.coerceIn(0,count-1).toString())).use{
                check(it.moveToFirst())
                val bytes=it.getBlob(0)
                count to requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size))
            }
        }
        val index=-book-1
        val file=File(host.cacheDir,"edition09-"+index+".pdf")
        if(!file.isFile){
            val tmp=File.createTempFile("edition",".part",host.cacheDir)
            try{
                host.assets.open("scans/"+index+".pdf").use{input->tmp.outputStream().use{input.copyTo(it,131072)}}
                check(tmp.renameTo(file))
            }finally{tmp.delete()}
        }
        val fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)
        val pdf=try{PdfRenderer(fd)}catch(e:Exception){fd.close();throw e}
        return pdf.use{
            pdf.openPage(request.coerceIn(0,pdf.pageCount-1)).use{p->
                val scale=minOf(1400f/p.width,2100f/p.height)
                val bitmap=Bitmap.createBitmap((p.width*scale).toInt(),(p.height*scale).toInt(),Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(Color.WHITE)
                p.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                pdf.pageCount to bitmap
            }
        }
    }

    fun view(title:String,book:Int,filename:String){
        val dialog=Dialog(host,android.R.style.Theme_Material_NoActionBar)
        val column=LinearLayout(host).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(navy);fitsSystemWindows=true}
        val image=ImageView(host)
        val bar=LinearLayout(host).apply{layoutDirection=View.LAYOUT_DIRECTION_RTL}
        val slider=SeekBar(host)
        val header=TextView(host).apply{gravity=Gravity.CENTER;setTextColor(gold);textSize=17f}
        column.addView(header,-1,host.dp(48))
        column.addView(image,LinearLayout.LayoutParams(-1,0,1f))
        column.addView(slider,-1,host.dp(42));column.addView(bar,-1,host.dp(60))
        dialog.setContentView(column)
        val key="scan:"+filename
        var page=host.pref.getInt(key,0)
        var mono=false
        var render:java.util.concurrent.Future<*>?=null
        fun showPage(request:Int){
            render?.cancel(false)
            image.setImageDrawable(null)
            header.text=title+" …"
            page=request.coerceAtLeast(0)
            render=work.submit{
                try{
                    val (count,bitmap)=readPage(book,request)
                    val pos=request.coerceIn(0,count-1)
                    host.runOnUiThread{
                        if(dialog.isShowing && page==request){
                            page=pos;slider.max=count-1;slider.progress=pos
                            header.text=title+"   ·   "+(pos+1)+" / "+count
                            image.setImageBitmap(bitmap)
                            host.pref.edit().putInt(key,pos).apply()
                        }
                    }
                }catch(e:Exception){host.runOnUiThread{header.text="تعذر عرض الصفحة"}}
            }
        }
        fun action(name:String,onTap:(TextView)->Unit){
            bar.addView(TextView(host).apply{
                text=name;setTextColor(gold);gravity=Gravity.CENTER
                setOnClickListener{onTap(this)}
            },LinearLayout.LayoutParams(0,-1,1f))
        }
        action("السابق"){showPage(page-1)}
        action("رمادي"){mono=!mono;it.text=if(mono)"الأصل" else "رمادي"
            image.colorFilter=if(mono)ColorMatrixColorFilter(ColorMatrix().apply{setSaturation(0f)}) else null}
        action("التالي"){showPage(page+1)}
        action("رجوع"){dialog.dismiss()}
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(s:SeekBar,n:Int,user:Boolean){if(user)header.text=title+" · "+(n+1)}
            override fun onStartTrackingTouch(s:SeekBar){}
            override fun onStopTrackingTouch(s:SeekBar){showPage(s.progress)}
        })
        dialog.setOnDismissListener{render?.cancel(false)}
        dialog.show();showPage(page)
    }
}