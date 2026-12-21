package masahif.alquran.alkarim

import android.content.res.AssetManager
import org.json.JSONArray
import java.io.InputStreamReader

val editions = listOf("الشمرلي المصري", "المدينة ١٤٠٥هـ", "المدينة ١٤٢٢هـ", "المدينة ١٤٣٩هـ")
private val files = listOf("Shamarly","Hafs","1422","1439")
private val marks = Regex("[ـً-ٰٟۖ-ۭ]")
private val alef = Regex("[أإآٱ]")
private val spaces = Regex("\\s+")
fun normalize(s:String) = s.replace(marks,"").replace(alef,"ا").replace('ى','ي').trim().replace(spaces," ")

private fun AssetManager.array(name:String) = open("editions/$name").bufferedReader().use { JSONArray(it.readText()) }

class Library(assets:AssetManager) {
    private val data=assets.array("verses.json")
    val verses=Array(data.length()){data.getJSONArray(it)}
    val search=Array(verses.size){normalize(verses[it].getString(4))}
    val names=verses.associate { it.getInt(0) to it.getString(1) }
    init { require(verses.size==6236 && names.size==114) }

    fun matches(id:Int):List<Int> {
        val source=search[id].split(' ')
        val scores=IntArray(search.size)
        for(i in search.indices){
            if(Thread.currentThread().isInterrupted) return emptyList()
            if(i==id)continue
            if(search[i]==search[id]){ scores[i]=source.size+1; continue }
            val words=search[i].split(' ')
            val run=IntArray(words.size+1)
            for(word in source) for(k in words.size downTo 1){
                run[k]=if(word==words[k-1])run[k-1]+1 else 0
                scores[i]=maxOf(scores[i],run[k])
            }
        }
        return search.indices.filter{scores[it]>=2}.sortedByDescending{scores[it]}
    }
}

class Layout(assets:AssetManager,val book:Int){
    val pages=assets.array(files[book]+".mushaf")
    val last=pages.length()-1
    val locations=IntArray(6236)
    val first=IntArray(last+1){-1}
    init {
        require(last==if(book==0)521 else 604)
        for(page in 1..last){
            val lines=pages.getJSONArray(page)
            for(i in 0 until lines.length()){
                val row=lines.getJSONArray(i)
                if(row.getInt(0)<0) continue
                val words=row.getJSONArray(1)
                for(w in 0 until words.length()){
                    val id=words.getJSONArray(w).getInt(0)
                    if(first[page]<0)first[page]=id
                    if(locations[id]==0)locations[id]=page
                }
            }
            require(first[page]>=0)
        }
        require(locations.all{it>0})
    }
}

fun aligned(a:List<String>,b:List<String>):Array<BooleanArray>{
    val lengths=Array(a.size+1){IntArray(b.size+1)}
    for(i in a.indices.reversed())for(j in b.indices.reversed())
        lengths[i][j]=if(a[i]==b[j])1+lengths[i+1][j+1] else maxOf(lengths[i+1][j],lengths[i][j+1])
    val keep=arrayOf(BooleanArray(a.size),BooleanArray(b.size))
    var i=0
    var j=0
    while(i<a.size && j<b.size){
        if(a[i]==b[j]){keep[0][i++]=true;keep[1][j++]=true}
        else if(lengths[i+1][j]>=lengths[i][j+1])i++ else j++
    }
    return keep
}