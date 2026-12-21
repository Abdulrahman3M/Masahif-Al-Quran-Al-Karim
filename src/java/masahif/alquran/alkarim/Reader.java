package masahif.alquran.alkarim;
import masahif.alquran.alkarim.ui.ReaderDock;
import masahif.alquran.alkarim.data.EditionStore;
import masahif.alquran.alkarim.search.VerseMatcher;
import masahif.alquran.alkarim.render.WordOutlines;
import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import android.text.*;
import android.util.LruCache;
import java.io.*;
import java.util.*;
import org.json.*;

public class Reader extends Activity {
 SharedPreferences pref; FrameLayout root; LinearLayout chrome,bar,dock,body,sheet; ScrollView scroll;
 Page canvas; TextView pageLabel; JSONArray verses,pages; String[] search,names=new String[115];int[] starts=new int[115];
 int page,selected=-1,green=0xff192346,gold=0xffba8c44,paper,ink,red,muted,card,bg,teal;
 boolean night,visible=true,practice;HashSet<Integer> revealed=new HashSet<>();
 Typeface q,bold,medium,uth;int edition,limit;String[] titles={"الشمرلي المصري","المدينة ١٤٠٥هـ","المدينة ١٤٢٢هـ","المدينة ١٤٣٩هـ"};int[] loc;
 int accent=0xff385bd7;boolean busy;
 LruCache<String,Typeface> cache=new LruCache<>(6);
 int dp(float a){return Math.round(a*getResources().getDisplayMetrics().density);}
 int W=-1,H=-2;
 String ar(int n){return String.format(new Locale("ar"),"%d",n);}
 String norm(String s){return s.replaceAll("[ـً-ٰٟۖ-ۭ]","").replaceAll("[أإآٱ]","ا").replace('ى','ي').replaceAll("\\s+"," ").trim();}
 JSONArray v(int j){return verses.optJSONArray(j);}
 String ref(int j){return v(j).optString(1)+"  ·  الآية "+ar(v(j).optInt(2))+"  ·  ص "+ar(loc[j]);}
 void colors(){
 night=pref.getBoolean("night",false);
 paper=night?0xff131b31:pref.getInt("paper",Color.WHITE);
 ink=night?0xfff5efdf:pref.getInt("ink",0xff201b13);
 red=night?0xffff8780:pref.getInt("red",0xffbd2836);
 muted=night?0xffb7c4db:0xff546383;card=night?0xff212b43:Color.WHITE;bg=night?0xff10172b:0xfff0f3fb;teal=night?0xffa7ccff:0xff304abb;
 getWindow().setStatusBarColor(paper);getWindow().setNavigationBarColor(paper);
 getWindow().getDecorView().setSystemUiVisibility(night?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
 }
 GradientDrawable round(int c,int r){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(r));return g;}
 LinearLayout box(boolean horizontal){LinearLayout a=new LinearLayout(this);a.setOrientation(horizontal?0:1);a.setGravity(Gravity.CENTER_VERTICAL);return a;}
 TextView tx(String s,int size,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(c);t.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);t.setPadding(dp(8),dp(5),dp(8),dp(5));t.setTypeface(size>=16?bold:medium);return t;}
 void flex(LinearLayout l,View t){l.addView(t,new LinearLayout.LayoutParams(0,H,1));}
 void tap(View t,Runnable r){t.setOnClickListener(x->r.run());t.setForeground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x28749e8c),null,round(Color.WHITE,14)));}
 TextView action(String s,Runnable r){TextView t=tx(s,15,teal);t.setGravity(17);t.setMinHeight(dp(46));tap(t,r);return t;}
 void put(View t){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(W,H);p.bottomMargin=dp(8);body.addView(t,p);}
 void heading(String s){TextView a=tx(s,17,night?0xffffd67e:0xff354d99);a.setPadding(dp(6),dp(13),dp(6),dp(8));put(a);}
 void row(String label,String detail,String tag,Runnable r){
 LinearLayout l=box(true);l.setPadding(dp(8),dp(8),dp(8),dp(8));l.setBackground(round(card,16));
 if(label.length()>0&&!Character.isDigit(label.charAt(0)))badge(l,label.contains("حفظ")?4:label.contains("المتشابهات")?12:label.contains("المظهر")?11:13,teal);LinearLayout b=box(false);b.addView(tx(label,17,ink));if(!detail.isEmpty())b.addView(tx(detail,13,muted));flex(l,b);
 if(tag!=null){TextView a=tx(tag,13,teal);a.setBackground(round(0x1785a5ff,12));l.addView(a);}
 if(r!=null)tap(l,r);put(l);}
 public void onCreate(Bundle saved){
 super.onCreate(saved);bold=Typeface.createFromAsset(getAssets(),"bold.ttf");medium=Typeface.createFromAsset(getAssets(),"medium.ttf");uth=Typeface.createFromAsset(getAssets(),"39.ttf");pref=getSharedPreferences("reader2",0);colors();edition=pref.getInt("edition",0);if(edition<0||edition>=titles.length)edition=0;page=pref.getInt("page",1);
 root=new FrameLayout(this);root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);root.setBackgroundColor(paper);
 root.setOnApplyWindowInsetsListener((a,w)->{a.setPadding(w.getSystemWindowInsetLeft(),w.getSystemWindowInsetTop(),w.getSystemWindowInsetRight(),w.getSystemWindowInsetBottom());return w;});
 setContentView(root);LinearLayout splash=box(false);splash.setGravity(17);ImageView logo=new ImageView(this);logo.setImageResource(getApplicationInfo().icon);splash.addView(logo,dp(96),dp(96));splash.addView(tx("مصاحف القرآن الكريم",22,teal));splash.addView(tx("حفص عن عاصم",14,muted));root.addView(splash);
 new Thread(()->{try{verses=EditionStore.verses(getAssets());pages=EditionStore.pages(getAssets(),edition);
 search=new String[verses.length()];for(int j=0;j<search.length;j++){JSONArray a=v(j);if(a.optInt(2)==1){starts[a.optInt(0)]=j;names[a.optInt(0)]=a.optString(1);}search[j]=norm(a.optString(4));}
 q=uth;reindex();font(1);font(page);runOnUiThread(this::start);
 }catch(Exception e){runOnUiThread(()->splash.addView(tx("تعذر فتح بيانات المصحف",16,red)));}}).start();}
 Typeface font(int number){
     return loadFont(edition,number);
 }

 Typeface loadFont(int book,int number){
     if(book==0||book==3)return uth;
     String path=(book==2?"v2/":"fonts/")+number+".ttf";
     Typeface cached=cache.get(path);
     if(cached!=null)return cached;
     try{
         android.graphics.fonts.Font face=new android.graphics.fonts.Font.Builder(getAssets(),path).build();
         android.graphics.fonts.FontFamily family=new android.graphics.fonts.FontFamily.Builder(face).build();
         Typeface type=new Typeface.CustomFallbackBuilder(family).setStyle(face.getStyle()).build();
         cache.put(path,type);
         return type;
     }catch(IOException error){
         throw new IllegalStateException(path,error);
     }
 }

 int[] indexPages(JSONArray data){
     int[] index=new int[6236];
     for(int n=data.length()-1;n>0;n--){
         JSONArray rows=data.optJSONArray(n);
         for(int l=0;l<rows.length();l++){
             JSONArray words=rows.optJSONArray(l).optJSONArray(1);
             if(words!=null)for(int w=0;w<words.length();w++)index[words.optJSONArray(w).optInt(0)]=n;
         }
     }
     return index;
 }
 void reindex(){
 limit=pages.length()-1;loc=indexPages(pages); page=Math.min(limit,Math.max(1,page));}
 int anchor(){if(selected>=0)return selected;JSONArray rows=pages.optJSONArray(page);for(int i=0;i<rows.length();i++){JSONArray words=rows.optJSONArray(i).optJSONArray(1);if(words!=null)return words.optJSONArray(0).optInt(0);}return 0;}
 void change(int target){
 if(busy)return;if(target==edition){hide();return;}
 int id=anchor();busy=true;Toast.makeText(this,"فتح "+titles[target],0).show();
 new Thread(()->{try{JSONArray next=EditionStore.pages(getAssets(),target);
 int[] positions=indexPages(next);
 int destination=positions[id];
 if(destination<1)throw new IOException();
 loadFont(target,1);
 loadFont(target,destination);
 runOnUiThread(()->{
     if(isDestroyed()||isFinishing())return;
     edition=target;pages=next;loc=positions;limit=next.length()-1;busy=false;
     canvas.setLayerType(target==2?View.LAYER_TYPE_SOFTWARE:View.LAYER_TYPE_NONE,null);
     pref.edit().putInt("edition",target).putInt("page",destination).apply();
     go(destination,id);
 });
 }catch(Exception e){runOnUiThread(()->{busy=false;Toast.makeText(this,"تعذر فتح المصحف",0).show();});}}).start();}
 void start(){
 root.removeAllViews();canvas=new Page();root.addView(canvas);
 bar=box(true);bar.setPadding(dp(6),0,dp(6),0);bar.addView(icon(7,"الرئيسية",this::home));pageLabel=action("",this::jump);pageLabel.setTypeface(bold);pageLabel.setTextSize(16);flex(bar,pageLabel);bar.addView(icon(1,"بحث",this::find));bar.addView(icon(2,"الإعدادات",this::settings));root.addView(bar,new FrameLayout.LayoutParams(W,dp(55),Gravity.TOP));
 dock=box(true);dock.setBackground(grad(0xff17254c,0xff243f92,18));dock.setElevation(dp(3));dock.setGravity(17);
 String[] labels={"الفهرس","المصاحف","علاماتي","تسميع"};Runnable[] funcs={()->index(0),this::library,this::marks,this::test};
 int[] icons={0,3,4,5};
 for(int i=0;i<labels.length;i++){
     Glyph glyph=new Glyph(icons[i]);
     glyph.color=i==1?0xffffda90:0xffe1ecff;
     LinearLayout cell=ReaderDock.item(glyph,tx(labels[i],14,Color.WHITE),dp(29),funcs[i]);
     cell.setForeground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x40ffffff),null,round(Color.WHITE,14)));
     flex(dock,cell);
 } FrameLayout.LayoutParams pos=new FrameLayout.LayoutParams(W,dp(72),Gravity.BOTTOM);pos.setMargins(dp(14),0,dp(14),dp(9));root.addView(dock,pos);visible=pref.getBoolean("show",true);refresh();if(!pref.getBoolean("visited",false)){home();pref.edit().putBoolean("visited",true).apply();}
 }
 Glyph icon(int k,String desc,Runnable f){Glyph g=new Glyph(k);g.setContentDescription(desc);g.setLayoutParams(new LinearLayout.LayoutParams(dp(46),dp(46)));tap(g,f);return g;}
 class Glyph extends View{
 int type,color=teal;Drawable art;
 Glyph(int k){super(Reader.this);type=k;art=getDrawable(getResources().getIdentifier("m"+k,"drawable",getPackageName())).mutate();}
 protected void onDraw(Canvas c){int u=Math.min(Math.min(getWidth(),getHeight()),dp(32));int x=(getWidth()-u)/2,y=(getHeight()-u)/2;art.setBounds(x,y,x+u,y+u);art.setTint(color);art.draw(c);}
 }
 GradientDrawable grad(int a,int b,int r){GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});g.setCornerRadius(dp(r));return g;}
 void badge(LinearLayout parent,int icon,int col){Glyph g=new Glyph(icon);g.color=col;g.setBackground(round((col&0xffffff)|0x1a000000,15));parent.addView(g,dp(46),dp(46));}
  void refresh(){root.setBackgroundColor(paper);bar.setVisibility(visible?0:8);dock.setVisibility(visible?0:8);dock.getChildAt(3).setBackground(practice?round(0xff126960,14):null);dock.getChildAt(3).setSelected(practice);pageLabel.setTextColor(teal);pageLabel.setText(practice?"إنهاء التسميع":titles[edition]+"  ·  "+ar(page));for(int i=0;i<bar.getChildCount();i++)if(bar.getChildAt(i) instanceof Glyph)((Glyph)bar.getChildAt(i)).color=teal;canvas.invalidate();bar.invalidate();}
 void go(int p,int j){if(p<1||p>limit)return;
 try{font(p);}catch(RuntimeException error){Toast.makeText(this,"تعذر تحميل خط الصفحة، حاول مجددًا",Toast.LENGTH_LONG).show();return;}
 hide();page=p;selected=j;revealed.clear();pref.edit().putInt("page",p).apply();refresh();}
 void open(int j){go(loc[j],j);}
 void test(){practice=!practice;revealed.clear();selected=-1;visible=true;refresh();Toast.makeText(this,practice?"المس الآية لكشفها ثم المسها لإخفائها":"انتهى التسميع",0).show();}
 class Page extends View{
 final WordOutlines mainWords=new WordOutlines(),openingWords=new WordOutlines();
 Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);ArrayList<RectF> rects=new ArrayList<>();ArrayList<Integer> ids=new ArrayList<>();float width,lineH,left,top;
 GestureDetector gest;
 Page(){super(Reader.this);if(edition==2)setLayerType(View.LAYER_TYPE_SOFTWARE,null);gest=new GestureDetector(Reader.this,new GestureDetector.SimpleOnGestureListener(){
 public boolean onDown(MotionEvent e){return true;}
 public boolean onSingleTapUp(MotionEvent e){int j=hit(e);if(practice&&j>=0){if(!revealed.add(j))revealed.remove(j);invalidate();return true;}
 if(e.getY()>getHeight()*.9&&Math.abs(e.getX()-getWidth()/2)<dp(55)){jump();return true;}
 if(e.getX()<dp(24)||e.getX()>getWidth()-dp(24)){go(page+(e.getX()<dp(24)?1:-1),-1);return true;}
 visible=!visible;selected=-1;refresh();return true;}
 public void onLongPress(MotionEvent e){int j=hit(e);if(j>=0&&!practice){performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);selected=j;invalidate();verse(j);}}
 public boolean onFling(MotionEvent a,MotionEvent b,float vx,float vy){if(a==null||Math.abs(vx)<Math.abs(vy)||Math.abs(b.getX()-a.getX())<dp(35))return false;int d=b.getX()>a.getX()?1:-1;go(page+d,-1);setTranslationX(-d*dp(25));animate().translationX(0).setDuration(180).start();return true;}
 });}
 int hit(MotionEvent e){for(int i=0;i<ids.size();i++)if(rects.get(i).contains(e.getX(),e.getY()))return ids.get(i);return -1;}
 public boolean onTouchEvent(MotionEvent e){return gest.onTouchEvent(e);}
 void label(Canvas c,String s,float x,float y,float size,int col,Typeface type){p.setTypeface(type);p.setTextSize(size);p.setColor(col);p.setTextAlign(Paint.Align.CENTER);c.drawText(s,x,y-(p.ascent()+p.descent())/2,p);}
 protected void onDraw(Canvas c){
 float w=getWidth(),h=getHeight(),start=visible?dp(54):0,end=visible?dp(85):0,head=dp(30),foot=dp(31);
 float room=h-start-end-head-foot;if(room<60)return;
 int margin=dp(pref.getInt("margin",12));width=Math.min(w-margin*2,room*.65f);left=(w-width)/2;
 lineH=Math.min(room/15,width*.147f);top=start+head+(room-15*lineH)/2;
 JSONArray lines=pages.optJSONArray(page);int first=-1,last=0;
 for(int i=0;i<lines.length();i++){JSONArray l=lines.optJSONArray(i);if(l.optInt(0)>=0){JSONArray a=l.optJSONArray(1);if(first<0)first=a.optJSONArray(0).optInt(0);last=a.optJSONArray(a.length()-1).optInt(0);}}
 if(first<0)return;
 String title=v(first).optString(1);if(!title.equals(v(last).optString(1)))title+=" • "+v(last).optString(1);
 float y=top-head/2;
 label(c,title,left+width*.20f,y,dp(13),teal,Typeface.DEFAULT_BOLD);
 label(c,"الجزء "+ar(v(first).optInt(6)),left+width*.83f,y,dp(13),teal,Typeface.DEFAULT_BOLD);
 label(c,"۞",w/2,y,dp(15),gold,Typeface.DEFAULT);
 if(pref.getBoolean("frame",true)){p.setColor(0x609f864e);p.setStrokeWidth(dp(1));c.drawLine(left,top,left+width,top,p);c.drawLine(left,top+15*lineH,left+width,top+15*lineH,p);}
 rects.clear();ids.clear();
 float dy=Math.min(15f/lines.length(),1.45f)*lineH;float y0=top+(15*lineH-lines.length()*dy)/2;
 for(int i=0;i<lines.length();i++){
 JSONArray l=lines.optJSONArray(i);int m=l.optInt(0);float cy=y0+(i+.5f)*dy;
 if(m==-1){RectF r=new RectF(left,cy-dy*.43f,left+width,cy+dy*.43f);p.setColor(night?0xff263555:0xfff0ebd4);c.drawRoundRect(r,dy*.19f,dy*.19f,p);
 p.setStyle(Paint.Style.STROKE);p.setColor(gold);p.setStrokeWidth(1.5f);c.drawRoundRect(r,dy*.19f,dy*.19f,p);r.inset(4,4);c.drawRoundRect(r,dy*.17f,dy*.17f,p);p.setStyle(Paint.Style.FILL);
 for(float x:new float[]{left+dy*.6f,left+width-dy*.6f}){c.save();c.translate(x,cy);for(int z=0;z<8;z++){p.setColor(z%2==0?teal:gold);c.drawOval(-dy*.055f,-dy*.31f,dy*.055f,-dy*.075f,p);c.rotate(45);}c.restore();}
 label(c,"سورة "+names[l.optInt(1)],w/2,cy-dy*.05f,dy*.46f,teal,q);
 }else if(m==-2){render(c,pages.optJSONArray(1).optJSONArray(1).optJSONArray(1),true,true,cy,dy);}
 else render(c,l.optJSONArray(1),m==1,false,cy,dy);
 }
 float fy=top+15*lineH+foot/2;p.setColor(0x20ac8b45);c.drawRoundRect(w/2-dp(33),fy-dp(12),w/2+dp(33),fy+dp(12),dp(12),dp(12),p);
 label(c,ar(page),w/2,fy,dp(14),teal,Typeface.DEFAULT_BOLD);
 if(practice)label(c,"تسميع",left+dp(35),fy,dp(12),red,Typeface.DEFAULT);
 }
 void arabic(Canvas c,JSONArray a,boolean centered,boolean basmala,float cy,float dy){
 int count=a.length()-(basmala?1:0);float sum=0;float[] sizes=new float[count];
 for(int i=0;i<count;i++){JSONArray word=a.optJSONArray(i);sizes[i]=word.optInt(1)==4?89:p.measureText(word.optString(2));sum+=sizes[i];}
 float sz=Math.min(dy*.65f,width/(page<=2?10f:14.5f));
 float spacing=centered?16:Math.max(8,Math.min(40,(width*100/sz-sum)/Math.max(1,count-1)));
 sum+=spacing*(count-1);float sx=Math.min(width/sum,sz/100*(centered?1:1.14f));float x=sum/2;
 c.save();c.translate(getWidth()/2f,cy+sz*.27f);c.scale(sx,sz/100);
 for(int i=0;i<count;i++){
 JSONArray word=a.optJSONArray(i);int j=word.optInt(0),k=word.optInt(1);float right=x;x-=sizes[i];
 boolean hidden=practice&&!basmala&&!revealed.contains(j)&&k!=4;
 int col=((k==1&&pref.getBoolean("allah",true))||(k==2&&pref.getBoolean("rab",true))||(k==3&&pref.getBoolean("rahman",false)))?red:ink;
 if(selected==j&&!basmala){p.setColor(0x447588ef);c.drawRoundRect(x-4,-91,right+4,40,9,9,p);}
 if(hidden){p.setColor(0x55899dbc);c.drawRoundRect(x,-20,right,-5,8,8,p);}
 else if(k==4){p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(pref.getBoolean("numbers",true)?gold:ink);c.drawCircle(x+44,-26,39,p);c.drawCircle(x+44,-26,34,p);p.setStyle(Paint.Style.FILL);label(c,word.optString(2),x+44,-26,42,ink,Typeface.DEFAULT_BOLD);p.setTypeface(uth);p.setTextSize(100);p.setTextAlign(Paint.Align.LEFT);}
 else{p.setColor(col);c.drawText(word.optString(2),x,0,p);}
 if(!basmala){rects.add(new RectF(getWidth()/2f+x*sx,cy-dy/2,getWidth()/2f+right*sx,cy+dy/2));ids.add(j);}x-=spacing;
 }c.restore();}
 void render(Canvas c,JSONArray a,boolean centered,boolean basmala,float cy,float dy){
 p.setTypeface(font(basmala?1:page));p.setTextAlign(Paint.Align.LEFT);p.setTextSize(100);
 int count=a.length()-(basmala?1:0);if(edition==0||edition==3){arabic(c,a,centered,basmala,cy,dy);return;}float total=0;
 WordOutlines outlines=edition==2?(basmala?openingWords:mainWords):null;
 if(outlines!=null)outlines.select(p.getTypeface());
 for(int i=0;i<count;i++){
     String g=a.optJSONArray(i).optString(2);
     for(int k=0;k<g.length();k++)total+=outlines==null?p.measureText(g,k,k+1):outlines.width(g,k);
 }
 if(total<=0)return;
 float factor=width*100/total;if(centered)factor=Math.min(factor,Math.min(width/(page<3?10.2f:13.9f),dy*.72f));
 float size=Math.min(factor,dy*.73f);float x=total*.5f,y=cy+size*.29f;
 c.save();c.translate(getWidth()/2f,y);c.scale(factor/100,size/100);
 for(int i=0;i<count;i++){
 JSONArray word=a.optJSONArray(i);int j=word.optInt(0),k=word.optInt(1);String g=word.optString(2);float right=x;
 boolean hide=practice&&!basmala&&!revealed.contains(j)&&k!=4;
 int col=k==4&&pref.getBoolean("numbers",true)?(night?0xffebca83:0xff806632):
 ((k==1&&pref.getBoolean("allah",true))||(k==2&&pref.getBoolean("rab",true))||(k==3&&pref.getBoolean("rahman",false)))?red:ink;
 for(int z=0;z<g.length();z++){
 float advance=outlines==null?p.measureText(g,z,z+1):outlines.width(g,z);x-=advance;
 if(!basmala&&selected==j){p.setColor(0x447388dc);c.drawRect(x,-92,x+advance,44,p);}
 p.setColor(col);if(!hide){
     if(outlines!=null)outlines.draw(c,p,g,z,x);
     else c.drawText(g,z,z+1,x,0,p);
 }
 }
 if(hide){p.setColor(0x40ad9756);c.drawRoundRect(x+3,-21,right-3,-4,8,8,p);}
 if(!basmala){rects.add(new RectF(getWidth()/2f+x*factor/100,cy-dy/2,getWidth()/2f+right*factor/100,cy+dy/2));ids.add(j);}
 }c.restore();
 }
 }
 void hide(){if(sheet!=null){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);root.removeView(sheet);sheet=null;}}
 void panel(String title){
 hide();sheet=box(false);sheet.setClickable(true);sheet.setBackgroundColor(bg);LinearLayout header=box(true);header.setPadding(dp(12),dp(12),dp(12),dp(12));header.setBackground(grad(0xff213464,0xff101831,0));Glyph back=icon(8,"عودة",this::hide);back.color=0xffffd884;header.addView(back);flex(header,tx(title,21,Color.WHITE));sheet.addView(header,W,H);
 scroll=new ScrollView(this);body=box(false);body.setGravity(Gravity.TOP);body.setPadding(dp(14),dp(12),dp(14),dp(36));scroll.addView(body,W,H);sheet.addView(scroll,W,W);root.addView(sheet);sheet.setTranslationY(dp(22));sheet.animate().translationY(0).setDuration(180).start();}
 public void onBackPressed(){if(sheet!=null)hide();else if(practice)test();else if(!visible){visible=true;refresh();}else super.onBackPressed();}
 void jump(){if(practice){test();return;}panel("الانتقال إلى صفحة");EditText e=field("من ١ إلى "+ar(limit));e.setInputType(2);e.setText(ar(page));e.selectAll();SeekBar seek=new SeekBar(this);seek.setMax(limit-1);seek.setProgress(page-1);seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean u){if(u)e.setText(ar(n+1));}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});put(seek);
 row("فتح الصفحة","", "انتقال",()->{try{int n=Integer.parseInt(e.getText().toString());if(n>=1&&n<=limit){go(n,-1);return;}}catch(Exception ex){}e.setError("آخر صفحة "+ar(limit));});row("فهرس السور والأجزاء والأحزاب","","‹",()->index(0));}
 EditText field(String hint){EditText e=new EditText(this);e.setTextColor(ink);e.setHintTextColor(muted);e.setHint(hint);e.setBackground(round(card,14));e.setPadding(dp(16),dp(15),dp(16),dp(15));e.setSingleLine();put(e);return e;}
 void index(int tab){
 panel("الفهرس");LinearLayout tabs=box(true);String[] labels={"السور","الأجزاء","الأحزاب"};for(int i=0;i<3;i++){int k=i;TextView t=action(labels[i],()->index(k));if(tab==i){t.setBackground(round(green,13));t.setTextColor(Color.WHITE);}flex(tabs,t);}put(tabs);
 int prior=0;for(int j=0;j<search.length;j++){int id=v(j).optInt(tab==0?0:tab+5);if(id==prior)continue;prior=id;int dest=j;row((tab==0?ar(id)+"   "+names[id]:tab==1?"الجزء "+ar(id):"الحزب "+ar(id)),tab==0?"":v(j).optString(1)+"  ·  "+ar(v(j).optInt(2)),"ص "+ar(loc[j]),()->open(dest));}}
 TextView ayah(int j){TextView t=tx(v(j).optString(3),22,ink);t.setTypeface(q);t.setLineSpacing(dp(4),1);t.setBackground(round(card,15));t.setPadding(dp(14),dp(8),dp(14),dp(10));return t;}
 void result(int j){LinearLayout a=box(false);a.setBackground(round(card,16));a.addView(tx(ref(j),14,teal));a.addView(ayah(j));tap(a,()->open(j));put(a);}
 void find(){panel("البحث في القرآن");EditText e=field("اكتب كلمة أو جزءًا من آية");heading("البحث بالإملاء المعتاد مع التشكيل أو بدونه");
 e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence a,int b,int c,int d){}public void afterTextChanged(Editable a){}public void onTextChanged(CharSequence a,int b,int c,int d){body.removeViews(1,body.getChildCount()-1);String s=norm(a.toString());if(s.isEmpty())return;ArrayList<Integer> hits=new ArrayList<>();for(int i=0;i<search.length;i++)if(search[i].contains(s)||v(i).optString(3).contains(a))hits.add(i);heading(ar(hits.size())+" نتيجة");results(hits,0);}});
 e.requestFocus();e.postDelayed(()->((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(e,1),220);}
 void results(ArrayList<Integer> hits,int from){int end=Math.min(from+20,hits.size());for(int i=from;i<end;i++)result(hits.get(i));if(end<hits.size())put(action("عرض المزيد",()->{body.removeViewAt(body.getChildCount()-1);results(hits,end);}));}
 void verse(int j){panel(ref(j));put(ayah(j));row("المتشابهات اللفظية","حسب أطول عبارة مشتركة","‹",()->similar(j));row("نسخ الآية","بالرسم العثماني","نسخ",()->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(ref(j),v(j).optString(3)));hide();});
 String key="note"+j;EditText e=field("أضف ملاحظة اختيارية");e.setSingleLine(false);e.setText(pref.getString(key,""));row("حفظ في علاماتي","","حفظ",()->{pref.edit().putString(key,e.getText().toString()).apply();hide();});if(pref.contains(key))row("إزالة العلامة والملاحظة","","حذف",()->new AlertDialog.Builder(this).setMessage("حذف هذه العلامة وملاحظتها؟").setPositiveButton("حذف",(d,b)->{pref.edit().remove(key).apply();hide();}).setNegativeButton("رجوع",null).show());}
 void marks(){panel("علاماتي");int n=0;for(int j=0;j<search.length;j++)if(pref.contains("note"+j)){int id=j;row(ref(j),pref.getString("note"+j,""),"فتح",()->open(id));n++;}if(n==0)row("ابدأ بحفظ آية","اضغط مطولًا على أي آية ثم اختر حفظ في علاماتي.",null,null);}
 void chooseVerse(int source){
     panel(source<0?"البحث عن المتشابهات":"اختر آية للمقارنة");
     EditText input=field("عبارة أو مرجع مثل ٢:٢٥٥");
     if(source>=0)put(ayah(source));
     int fixed=body.getChildCount();
     Runnable lookup=()->{
         body.removeViews(fixed,body.getChildCount()-fixed);
         String query=norm(input.getText().toString());
         if(query.isEmpty())return;
         for(int n=0;n<10;n++)query=query.replace((char)('٠'+n),(char)('0'+n));
         ArrayList<Integer> ids=new ArrayList<>();
         for(int i=0;i<search.length;i++){
             if(i==source)continue;
             if(search[i].contains(query)||query.equals(v(i).optInt(0)+":"+v(i).optInt(2)))ids.add(i);
         }
         heading(ar(ids.size())+" نتيجة");
         comparisonRows(source,ids,0);
     };
     input.addTextChangedListener(new TextWatcher(){
         public void beforeTextChanged(CharSequence s,int i,int n,int c){}
         public void onTextChanged(CharSequence s,int i,int n,int c){}
         public void afterTextChanged(Editable s){input.removeCallbacks(lookup);input.postDelayed(lookup,240);}
     });
     input.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
         public void onViewAttachedToWindow(View view){}
         public void onViewDetachedFromWindow(View view){input.removeCallbacks(lookup);}
     });
 }

 void comparisonRows(int source,List<Integer> ids,int offset){
     int end=Math.min(offset+12,ids.size());
     for(int i=offset;i<end;i++){
         int id=ids.get(i);
         LinearLayout cell=box(false);
         cell.setBackground(round(card,16));
         cell.addView(tx(ref(id)+(source<0?"  ·  المتشابهات":"  ·  مقارنة"),14,teal));
         cell.addView(ayah(id));
         tap(cell,()->{if(source<0)similar(id);else compareVerses(source,id);});
         put(cell);
     }
     if(end<ids.size())put(action("عرض المزيد",()->{
         body.removeViewAt(body.getChildCount()-1);
         comparisonRows(source,ids,end);
     }));
 }

 void similar(int source){
     panel("المتشابهات اللفظية");
     heading(ref(source));
     put(ayah(source));
     put(action("اختيار آية أخرى للمقارنة",()->chooseVerse(source)));
     LinearLayout owner=body;
     heading("جارٍ البحث عن عبارات مشتركة…");
     new Thread(()->{
         List<Integer> ids=VerseMatcher.matches(search,source);
         runOnUiThread(()->{
             if(isDestroyed()||sheet==null||owner!=body)return;
             body.removeViewAt(body.getChildCount()-1);
             heading(ids.isEmpty()?"لم نجد تطابقًا أو كلمتين متتاليتين":ar(ids.size())+" نتيجة · الأطول اشتراكًا أولًا");
             comparisonRows(source,ids,0);
         });
     }).start();
 }

 void compareVerses(int first,int second){
     panel("مقارنة الآيات");
     int[] ids={first,second};
     String[] texts={v(first).optString(3),v(second).optString(3)};
     boolean[][] shared=VerseMatcher.shared(texts[0].split(" "),texts[1].split(" "));
     heading(texts[0].equals(texts[1])?"النصّان متطابقان":"التظليل يبيّن اختلاف الكلمات أو ضبطها");
     for(int side=0;side<2;side++){
         int id=ids[side];
         heading(ref(id));
         TextView text=ayah(id);
         SpannableString marked=new SpannableString(texts[side]);
         int start=0;
         for(boolean same:shared[side]){
             int end=texts[side].indexOf(' ',start);
             if(end<0)end=marked.length();
             if(!same)marked.setSpan(new android.text.style.BackgroundColorSpan(
                     side==0?0x66efa929:0x6631bba6),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
             start=end+1;
         }
         text.setText(marked);
         put(text);
         put(action("فتح في المصحف",()->open(id)));
     }
     put(action("العودة إلى المتشابهات",()->similar(first)));
     put(action("مقارنة بآية أخرى",()->chooseVerse(first)));
 }
  void toggle(String name,String key,boolean def){
 LinearLayout a=box(true);a.setPadding(dp(7),dp(6),dp(10),dp(6));a.setBackground(round(card,15));badge(a,name.contains("ليلي")?10:name.contains("تلوين")||name.contains("ربّ")||name.contains("الجلالة")?6:2,teal);flex(a,tx(name,16,ink));Switch s=new Switch(this);s.setChecked(pref.getBoolean(key,def));s.setContentDescription(name);s.setThumbTintList(android.content.res.ColorStateList.valueOf(s.isChecked()?0xff5269da:0xffa7b7b1));s.setOnCheckedChangeListener((b,on)->{pref.edit().putBoolean(key,on).apply();s.setThumbTintList(android.content.res.ColorStateList.valueOf(on?0xff5269da:0xffa7b7b1));colors();refresh();if(key.equals("night"))settings();else preview.invalidate();});a.addView(s);tap(a,s::toggle);put(a);}
 Page preview;
 void palette(String key,String title,int[] values,int chosen){
 heading(title);LinearLayout l=box(true);l.setPadding(dp(7),dp(7),dp(7),dp(7));l.setBackground(round(card,16));
 for(int col:values){TextView t=action(chosen==col?"✓":"",()->{int y=scroll.getScrollY();pref.edit().putInt(key,col).putBoolean("night",false).apply();colors();refresh();settings();scroll.post(()->scroll.scrollTo(0,y));});t.setTextColor(Color.red(col)>215&&Color.green(col)>190?green:Color.WHITE);GradientDrawable g=round(col,30);g.setStroke(dp(1),0x50958063);t.setBackground(g);t.setMinHeight(0);t.setContentDescription(title+Integer.toHexString(col));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(39),1);lp.setMargins(dp(4),0,dp(4),0);l.addView(t,lp);}put(l);}
 void settings(){
 panel("المظهر والإعدادات");
 preview=new Page(){protected void onDraw(Canvas c){width=getWidth()-dp(28);render(c,pages.optJSONArray(1).optJSONArray(1).optJSONArray(1),true,true,getHeight()/2f,dp(62));}public boolean onTouchEvent(MotionEvent e){return false;}};
 preview.setBackground(round(paper,17));body.addView(preview,W,dp(83));
 heading("القراءة");toggle("الوضع الليلي","night",false);toggle("إظهار الفواصل الزخرفية","frame",true);toggle("إظهار الأدوات عند الفتح","show",true);
 row("هوامش الصفحة","تضبط عرض السطور مع الحفاظ على توزيعها",ar(pref.getInt("margin",12)),()->{pref.edit().putInt("margin",pref.getInt("margin",12)==12?5:pref.getInt("margin",12)==5?22:12).apply();refresh();settings();});
 heading("تلوين الكلمات");toggle("لفظ الجلالة واللهم","allah",true);toggle("صيغ ربّ","rab",true);toggle("الرحمن والرحيم","rahman",false);toggle("أرقام الآيات بالذهبي","numbers",true);
 put(tx("التلوين آلي بحسب اللفظ وقد يختلف المعنى باختلاف السياق.",13,muted));
 palette("paper","ورق المصحف النهاري",new int[]{0xfffff9eb,0xfff8efd8,0xfffffdf7,0xffeaf3e9,0xfff3f0ea,0xffffffff},paper);
 palette("ink","لون الحبر",new int[]{0xff201b13,0xff000000,0xff153a33,0xff26324a,0xff503b2d,0xff392337},ink);
 palette("red","لون التمييز",new int[]{0xffbd2836,0xffa21218,0xff087456,0xff7b4592,0xff214faf,0xff984700},red);
 row("استعادة المظهر الافتراضي","تبقى العلامات والملاحظات محفوظة","استعادة",()->{SharedPreferences.Editor ed=pref.edit();for(String s:"paper ink red night margin frame numbers show allah rab rahman".split(" "))ed.remove(s);ed.apply();colors();refresh();settings();});
 heading("دليل القراءة");row("لمسة واحدة لإخفاء الأدوات","اسحب يمينًا للتقدم، أو المس الحافة اليسرى. اضغط مطولًا على الآية للملاحظات والمتشابهات. اضغط رقم الصفحة للانتقال.",null,null);
 row("مصاحف القرآن الكريم","الإصدار 0.0.1-alpha04  |  بيانات وخطوط V1 من Quran.com، وفهرس QUL ونص البحث من Quran.com ونص النسخ من Risan Quran JSON وفق CC BY 4.0. للمراجعة والاختبار.",null,null);
 }
 class Cover extends View{
 int n;Cover(int i){super(Reader.this);n=i;}
 protected void onDraw(Canvas c){Paint b=new Paint(1);float w=getWidth(),h=getHeight();c.scale(w/90,h/122);
 int[] tones={0xff783948,0xff165456,0xff233a74,0xff543970};
 b.setColor(tones[n]);c.drawRoundRect(1,1,89,121,8,8,b);
 b.setColor(0x40000000);c.drawRoundRect(79,1,87,121,4,4,b);b.setStyle(Paint.Style.STROKE);b.setColor(0xffffdb8e);b.setStrokeWidth(1.2f);c.drawRoundRect(7,7,82,115,5,5,b);
 c.drawRoundRect(10,10,79,112,4,4,b);c.save();c.translate(44,60);
 for(int i=0;i<12;i++){c.rotate(30);c.drawOval(-6,-29,6,-13,b);}
 b.setStyle(Paint.Style.FILL);c.drawCircle(0,0,12,b);b.setColor(tones[n]);c.drawCircle(0,0,9,b);c.restore();
 for(int y:new int[]{20,101}){b.setColor(0xffffdb8e);c.drawLine(26,y,62,y,b);c.drawCircle(44,y,3,b);}
 }}
 void home(){panel("مصاحف القرآن الكريم");
 LinearLayout hero=box(true);hero.setPadding(dp(16),dp(22),dp(16),dp(22));hero.setBackground(grad(0xff294cc1,0xff13234b,18));
 LinearLayout info=box(false);info.addView(tx("متابعة القراءة",15,0xffffda90));info.addView(tx("سورة "+v(anchor()).optString(1),24,Color.WHITE));info.addView(tx(titles[edition]+"  •  ص "+ar(page),15,0xffe1e8ff));flex(hero,info);hero.addView(new Cover(edition),dp(80),dp(111));tap(hero,this::hide);put(hero);
 row("المتشابهات اللفظية","ابحث عن آية وقارن مواضعها","بحث",()->chooseVerse(-1));heading("الوصول السريع");
 String[] label={"الفهرس","البحث","المصاحف","علاماتي","التسميع","الإعدادات"};Runnable[] functions={()->index(0),this::find,this::library,this::marks,()->{hide();test();},this::settings};
 for(int i=0;i<6;i+=2){LinearLayout line=box(true);for(int k=i;k<i+2;k++){if(k>i)line.addView(new View(this),dp(10),1);LinearLayout tile=box(false);tile.setGravity(Gravity.CENTER);tile.setPadding(dp(4),dp(12),dp(4),dp(8));tile.setBackground(round(card,19));badge(tile,new int[]{0,1,3,4,5,2}[k],night?0xffa2bcff:new int[]{0xff365ad7,0xff00777c,0xff954059,0xff7652be,0xff267155,0xff42507f}[k]);TextView caption=tx(label[k],17,ink);caption.setGravity(Gravity.CENTER);tile.addView(caption,W,H);tap(tile,functions[k]);flex(line,tile);}put(line);}
 heading("مكتبتك");row("٤ مصاحف على الجهاز","حفص عن عاصم • متاحة دون اتصال","تبديل",this::library);
 }
 void downloads(){
     panel("تحميل مصاحف إضافية");
     put(tx("نزّل الملف من صفحة الطبعة، ثم افتحه من التنزيلات بقارئ المستندات. البحث والتسميع للطبعات المدمجة فقط.",15,muted));
     downloadRow("ورش عن نافع","warsh");
     downloadRow("قالون عن نافع","qaloon");
     row("فتح ملف محفوظ","اختر مصحفًا من جهازك","فتح",()->{
         Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("application/pdf");
         pick.addCategory(Intent.CATEGORY_OPENABLE);
         try{startActivityForResult(pick,81);}
         catch(ActivityNotFoundException e){Toast.makeText(this,"لا يوجد منتقي ملفات",Toast.LENGTH_LONG).show();}
     });
 }

 void downloadRow(String name,String key){
     row(name,"مصحف المدينة · ملف مستقل","تحميل",()->{
         android.net.Uri link=android.net.Uri.parse("https://surahquran.com/"+key+"-pdf.html");
         try{startActivity(new Intent(Intent.ACTION_VIEW,link));}
         catch(ActivityNotFoundException e){Toast.makeText(this,"يلزم متصفح لفتح المصدر",Toast.LENGTH_LONG).show();}
     });
 }

 @Override protected void onActivityResult(int request,int result,Intent data){
     super.onActivityResult(request,result,data);
     if(request!=81 || result!=RESULT_OK || data==null || data.getData()==null)return;
     if(!"content".equals(data.getData().getScheme()))return;
     Intent view=new Intent(Intent.ACTION_VIEW).setDataAndType(data.getData(),"application/pdf");
     view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
     try{startActivity(view);}
     catch(ActivityNotFoundException | SecurityException e){
         Toast.makeText(this,"تعذر فتح الملف. تأكد من وجود قارئ مستندات.",Toast.LENGTH_LONG).show();
     }
 }
 void library(){
 panel("مكتبة المصاحف");row("تحميل مصاحف إضافية","ورش وقالون · ملفات مستقلة","عرض",this::downloads);heading("حفص عن عاصم  •  ٤ طبعات مدمجة");
 for(int n=0;n<4;n++){
 int k=n;LinearLayout l=box(true);l.setBackground(round(card,20));l.setPadding(dp(12),dp(14),dp(12),dp(14));
 l.addView(new Cover(n),dp(68),dp(94));LinearLayout info=box(false);
 info.addView(tx(titles[n],18,ink));info.addView(tx(n==0?"٥٢١ صفحة • تنسيق تقريبي":"٦٠٤ صفحات • المدينة النبوية",14,muted));
 TextView use=tx(n==edition?"المصحف الافتراضي":"اختيار وفتح",14,n==edition?Color.WHITE:teal);use.setBackground(round(n==edition?accent:0x159092fe,11));info.addView(use,W,H);
 flex(l,info);if(n==edition){Glyph mark=new Glyph(9);l.addView(mark,dp(29),dp(29));}tap(l,()->change(k));put(l);}
 put(tx("يتبع الشمرلي فهرس الصفحات المصري بخط عثماني بديل. توزيع سطوره تقريبي. تحفظ المكتبة اختيارك وتفتح نفس الآية عند التبديل.",15,muted));
 heading("معلومات النسخة");put(tx("نسخة اختبار خاصة 0.0.1-alpha04. مطابقة النسخ المطبوعة والتلوين ما زالت قيد المراجعة.",14,muted));}
}
