package masahif.alquran.alkarim

import android.app.*
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.view.*
import android.widget.*
import java.io.File
import java.net.URL
import java.util.concurrent.Executors
import javax.net.ssl.HttpsURLConnection

class Shelf(private val host:Reader){
    private val work=Executors.newSingleThreadExecutor()
    private val directory=File(host.filesDir,"scans").apply{mkdirs()}
    private fun file(url:String)=File(directory,url.substringAfterLast('/'))
    fun saved(url:String)=file(url).isFile
    fun stop(){work.shutdownNow()}
    private fun open(f:File):PdfRenderer{
        val fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)
        try{return PdfRenderer(fd)}catch(e:Exception){fd.close();throw e}
    }
    fun fetch(items:Map<String,String>,refresh:()->Unit){
        val missing=items.filterValues{!saved(it)}
        if(missing.isEmpty()){
            if(items.size==1)view(items.keys.first(),file(items.values.first()))
            return
        }
        AlertDialog.Builder(host).setTitle("حفظ على الجهاز")
            .setMessage("عدد الملفات المتبقية "+missing.size+"\nالمجموعة كاملة نحو ٣ جيجابايت. استخدم شبكة واي فاي واترك الشاشة مفتوحة. يمكنك استكمال الملفات الناقصة لاحقًا.")
            .setNegativeButton("رجوع",null).setPositiveButton("تنزيل"){_,_->
                val box=AlertDialog.Builder(host).setTitle("تنزيل المصاحف").setMessage("جارٍ الاتصال")
                    .setCancelable(false).setNegativeButton("إيقاف",null).show()
                box.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val job=work.submit{
                    var failures=0
                    for((index,entry) in missing.entries.withIndex()){
                        if(Thread.currentThread().isInterrupted)break
                        val target=file(entry.value)
                        val tmp=File(directory,target.name+java.util.UUID.randomUUID()+".part")
                        try{
                            val connection=URL(entry.value).openConnection() as HttpsURLConnection
                            connection.apply{connectTimeout=15000;readTimeout=30000;instanceFollowRedirects=true}
                            try{
                                check(connection.responseCode==200)
                                val expected=connection.contentLengthLong
                                var total=0L
                                connection.inputStream.use{input->tmp.outputStream().buffered().use{output->
                                    val bytes=ByteArray(65536)
                                    var report=0L
                                    while(true){
                                        if(Thread.currentThread().isInterrupted)throw InterruptedException()
                                        val n=input.read(bytes)
                                        if(n<0)break
                                        total+=n
                                        check(total<=250000000)
                                        output.write(bytes,0,n)
                                        if(total>=report){
                                            report=total+1048576
                                            val msg=entry.key+"\n"+(index+1)+" / "+missing.size+"   ·   "+total/1048576+" م.ب"
                                            host.runOnUiThread{if(box.isShowing)box.setMessage(msg)}
                                        }
                                    }
                                }}
                                check(expected<0 || expected==total)
                            }finally{connection.disconnect()}
                            open(tmp).use{check(it.pageCount in 400..1500)}
                            check(tmp.renameTo(target))
                        }catch(e:InterruptedException){break}
                        catch(e:Exception){failures++}
                        finally{tmp.delete()}
                    }
                    host.runOnUiThread{
                        if(!host.isDestroyed && box.isShowing){
                            box.dismiss();refresh()
                            if(failures>0)Toast.makeText(host,"تعذر تنزيل "+failures+" من الملفات. أعد المحاولة.",Toast.LENGTH_LONG).show()
                            else if(items.size==1 && saved(items.values.first()))view(items.keys.first(),file(items.values.first()))
                        }
                    }
                }
                box.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener{job.cancel(true);box.dismiss();refresh()}
            }.show()
    }

    private fun view(title:String,file:File){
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
        val key="scan:"+file.name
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
                    open(file).use{pdf->
                        val count=pdf.pageCount
                        val pos=request.coerceIn(0,count-1)
                        pdf.openPage(pos).use{p->
                            val scale=minOf(1600f/p.width,2400f/p.height)
                            val bitmap=Bitmap.createBitmap((p.width*scale).toInt(),(p.height*scale).toInt(),Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            p.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            host.runOnUiThread{
                                if(dialog.isShowing && page==request){
                                    page=pos;slider.max=count-1;slider.progress=pos
                                    header.text=title+"   ·   "+(pos+1)+" / "+count
                                    image.setImageBitmap(bitmap)
                                    host.pref.edit().putInt(key,pos).apply()
                                }
                            }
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