package masahif.alquran.alkarim

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

class EditionPacks(private val context:Context) {
    private val assets=context.assets
    private val catalog=if("packs.json" in assets.list("").orEmpty())
        assets.open("packs.json").bufferedReader().use{JSONArray(it.readText())} else null
    val lite get()=catalog!=null
    private fun folder(book:Int)=File(context.filesDir,"edition-$book-v1")
    fun ready(book:Int)=!lite || folder(book).isDirectory
    fun name(book:Int)=catalog!!.getJSONObject(book).getString("name")
    fun font(book:Int,path:String)=File(folder(book),path)
    fun array(book:Int,name:String):JSONArray{
        val path="editions/$name"
        val input=if(lite)File(folder(book),path).inputStream() else assets.open(path)
        return input.bufferedReader().use{JSONArray(it.readText())}
    }

    // Authenticate the complete package against the embedded catalog before parsing.
    fun install(uri:Uri):Int{
        val expected=requireNotNull(catalog)
        val temp=File.createTempFile("pack-", ".zip",context.cacheDir)
        val stage=File(context.filesDir,temp.name+".staging")
        try{
            val digest=MessageDigest.getInstance("SHA-256")
            val limit=(0 until expected.length()).maxOf{expected.getJSONObject(it).getLong("size")}
            requireNotNull(context.contentResolver.openInputStream(uri)).use{input->
                temp.outputStream().use{out->
                    val block=ByteArray(65536)
                    var total=0L
                    while(true){
                        val count=input.read(block)
                        if(count<0)break
                        total+=count
                        require(total<=limit && !Thread.currentThread().isInterrupted)
                        digest.update(block,0,count)
                        out.write(block,0,count)
                    }
                }
            }
            val hash=digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)}
            val book=(0 until expected.length()).first{
                val row=expected.getJSONObject(it)
                row.getString("sha256")==hash && row.getLong("size")==temp.length()
            }
            if(ready(book))return book
            check(stage.mkdir())
            ZipFile(temp).use{zip->
                for(entry in zip.entries()){
                    val file=File(stage,entry.name)
                    require(file.canonicalPath.startsWith(stage.canonicalPath+File.separator))
                    file.parentFile!!.mkdirs()
                    zip.getInputStream(entry).use{source->file.outputStream().use{source.copyTo(it)}}
                }
            }
            check(stage.renameTo(folder(book)) || ready(book))
            return book
        }finally{
            temp.delete()
            if(stage.exists())stage.deleteRecursively()
        }
    }
}