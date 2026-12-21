package masahif.alquran.alkarim

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class Reference(val key:String,val title:String,val author:String,val source:String,val total:Int,val core:Boolean)
data class Passage(val n:Int,val heading:String,val body:String)

class Knowledge(private val context:Context) {
    private val catalog=JSONObject(context.assets.open("knowledge/catalog.json").bufferedReader().use{it.readText()})
    val books=catalog.getJSONArray("books").let{a->
        List(a.length()){i->
            val b=a.getJSONObject(i)
            Reference(b.getString("id"),b.getString("title"),b.getString("author"),b.getString("source"),b.getInt("total"),b.getBoolean("core"))
        }.associateBy{it.key}
    }
    val groups=catalog.getJSONObject("groups").let{g->
        g.keys().asSequence().associateWith{name->
            val a=g.getJSONArray(name)
            List(a.length()){books.getValue(a.getString(it))}
        }
    }
    private val core get()=File(context.filesDir,"essential-002.sqlite")
    private val extra get()=File(context.filesDir,"library-002.sqlite")
    val ready get()=extra.isFile
    fun remove()=extra.delete()
    fun available(b:Reference)=b.core||ready

    private fun copy(input:InputStream,base:Boolean,report:(Int)->Unit){
        val target=if(base)core else extra
        val meta=catalog.getJSONArray("files").getJSONArray(if(base)0 else 1)
        val size=meta.getLong(0)
        check(context.filesDir.usableSpace>size+8000000)
        val tmp=File.createTempFile("books",".part",context.filesDir)
        try{
            val digest=MessageDigest.getInstance("SHA-256")
            var total=0L
            var previous=-1
            tmp.outputStream().buffered().use{out->
                val buf=ByteArray(131072)
                while(true){
                    check(!Thread.currentThread().isInterrupted)
                    val n=input.read(buf)
                    if(n<0)break
                    total+=n
                    check(total<=size)
                    digest.update(buf,0,n);out.write(buf,0,n)
                    val percent=(100*total/size).toInt()
                    if(percent!=previous){report(percent);previous=percent}
                }
            }
            check(total==size && digest.digest().joinToString(""){"%02x".format(java.util.Locale.ROOT,it)}==meta.getString(1))
            check(tmp.renameTo(target))
        }finally{tmp.delete()}
    }
    fun install(uri:Uri,report:(Int)->Unit){
        requireNotNull(context.contentResolver.openInputStream(uri)).use{copy(it,false,report)}
    }
    private fun <T> query(base:Boolean,run:(SQLiteDatabase)->T):T{
        if(base && !core.exists())context.assets.open("knowledge/essential.sqlite").use{copy(it,true){}}
        val path=if(base)core else extra
        return SQLiteDatabase.openDatabase(path.path,null,SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS).use(run)
    }
    fun morph(id:Int)=query(true){db->
        db.rawQuery("SELECT detail FROM morph WHERE verse=?",arrayOf(id.toString())).use{c->
            if(c.moveToFirst())c.getString(0) else ""
        }
    }
    fun passage(b:Reference,n:Int)=query(b.core){db->
        db.rawQuery("SELECT title,body FROM entries WHERE book=? AND n=?",arrayOf(b.key,n.toString())).use{c->
            check(c.moveToFirst());Passage(n,c.getString(0),c.getString(1))
        }
    }
    fun linked(b:Reference,id:Int)=query(b.core){db->
        db.rawQuery("SELECT e.n,e.title,e.body FROM links l JOIN entries e ON l.book=e.book AND l.n=e.n WHERE l.book=? AND l.verse=? ORDER BY l.n",arrayOf(b.key,id.toString())).use{c->
            val items=mutableListOf<Passage>()
            while(c.moveToNext())items.add(Passage(c.getInt(0),c.getString(1),c.getString(2)))
            items
        }
    }
    fun search(b:Reference,term:String,from:Int)=query(b.core){db->
        val pattern=normalize(term).replace(" ","")
        val hits=mutableListOf<Pair<Int,String>>()
        db.rawQuery("SELECT n,title,body FROM entries WHERE book=? AND n>=? ORDER BY n",arrayOf(b.key,from.toString())).use{c->
            while(!Thread.currentThread().isInterrupted && hits.size<30 && c.moveToNext()){
                val title=c.getString(1)
                if(pattern.isEmpty()||normalize(title+" "+c.getString(2)).replace(" ","").contains(pattern))
                    hits.add(c.getInt(0) to title)
            }
        }
        hits
    }
}