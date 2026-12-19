package ir.medica.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import java.text.NumberFormat
import java.util.Locale

private data class Tariff(val code:String,val feature:String,val title:String,val description:String,val total:String,val professional:String,val technical:String,val anesthesia:String)

class MainActivity : Activity() {
    private val navy=Color.rgb(16,42,67)
    private val blue=Color.rgb(25,117,184)
    private val cyan=Color.rgb(67,174,207)
    private val page=Color.rgb(245,248,252)
    private val ink=Color.rgb(34,49,63)
    private val muted=Color.rgb(111,127,144)
    private val data= mutableListOf<Tariff>()
    private val favorites= mutableSetOf<String>()
    private lateinit var root:LinearLayout
    private lateinit var content:LinearLayout
    private lateinit var bottom:LinearLayout
    private var current="home"

    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun fmt(v:String)=try{NumberFormat.getNumberInstance(Locale("en","US")).format(v.toDouble())}catch(_:Exception){v}
    private fun num(v:String):Double?=v.replace("۰","0").replace("۱","1").replace("۲","2").replace("۳","3").replace("۴","4").replace("۵","5").replace("۶","6").replace("۷","7").replace("۸","8").replace("۹","9").replace(",","").trim().toDoubleOrNull()
    private fun shape(color:Int,r:Int=18)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat()}
    private fun blend(a:Int,b:Int)=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(a,b)).apply{cornerRadius=dp(22).toFloat()}
    private fun text(s:String,size:Float=14f,color:Int=ink,bold:Boolean=false)=TextView(this).apply{
        text=s;textSize=size;setTextColor(color);if(bold)setTypeface(typeface,Typeface.BOLD)
        gravity=Gravity.RIGHT or Gravity.CENTER_VERTICAL;textDirection=View.TEXT_DIRECTION_RTL;includeFontPadding=true
    }
    private fun lp(w:Int=-1,h:Int=-2,b:Int=0)=LinearLayout.LayoutParams(w,h).apply{if(b>0)bottomMargin=dp(b)}
    private fun card()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=shape(Color.WHITE,19);setPadding(dp(16),dp(15),dp(16),dp(15));elevation=dp(2).toFloat()}

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.statusBarColor=navy;window.navigationBarColor=Color.WHITE
        window.decorView.layoutDirection=View.LAYOUT_DIRECTION_RTL
        try{
            val a=JSONArray(assets.open("tariffs_1405.json").bufferedReader().use{it.readText()})
            for(i in 0 until a.length()){val o=a.getJSONObject(i);data.add(Tariff(o.optString("code"),o.optString("feature"),o.optString("title"),o.optString("description"),o.optString("total"),o.optString("professional"),o.optString("technical"),o.optString("anesthesia")))}
        }catch(_:Exception){}
        favorites.addAll(getSharedPreferences("medica",0).getStringSet("favorites",emptySet())?:emptySet())
        shell();home()
    }

    private fun shell(){
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(page)}
        setContentView(root)
        val head=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setBackgroundColor(navy);setPadding(dp(18),dp(13),dp(18),dp(13))}
        val brand=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        brand.addView(text("MEDICA  •  مدیکا",16f,Color.WHITE,true))
        brand.addView(text("سامانه تخصصی تعرفه و ارزیابی درمان",10.5f,Color.rgb(190,211,228)))
        head.addView(brand,LinearLayout.LayoutParams(0,-2,1f))
        head.addView(TextView(this).apply{text="M";textSize=21f;typeface=Typeface.DEFAULT_BOLD;gravity=Gravity.CENTER;setTextColor(Color.WHITE);background=shape(blue,14)},lp(dp(42),dp(42)))
        root.addView(head)
        val scroll=ScrollView(this).apply{isFillViewport=true;clipToPadding=false}
        content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(17),dp(19),dp(17),dp(22))}
        scroll.addView(content);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        bottom=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;background=shape(Color.WHITE,0);elevation=dp(10).toFloat();setPadding(dp(5),dp(7),dp(5),dp(7))}
        root.addView(bottom,lp())
        nav()
    }

    private fun nav(){
        bottom.removeAllViews()
        listOf(Triple("⌂","خانه","home"),Triple("⌕","جستجو","search"),Triple("∑","محاسبه","calc"),Triple("☆","ذخیره‌ها","fav")).forEach{item->
            val selected=current==item.third
            val v=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(0,dp(4),0,dp(4));setOnClickListener{when(item.third){"home"->home();"search"->search();"calc"->calculator();else->saved()}}}
            v.addView(TextView(this).apply{text=item.first;textSize=21f;gravity=Gravity.CENTER;setTextColor(if(selected)blue else muted)})
            v.addView(TextView(this).apply{text=item.second;textSize=10f;gravity=Gravity.CENTER;setTextColor(if(selected)blue else muted);if(selected)setTypeface(typeface,Typeface.BOLD)})
            bottom.addView(v,LinearLayout.LayoutParams(0,-2,1f))
        }
    }

    private fun section(title:String,sub:String?=null){
        val v=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        v.addView(text(title,19f,navy,true))
        if(!sub.isNullOrBlank())v.addView(text(sub,12f,muted).apply{setPadding(0,dp(4),0,0)})
        content.addView(v,lp(b=14))
    }
    private fun home(){
        current="home";nav();content.removeAllViews()
        val hero=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=blend(navy,blue);setPadding(dp(20),dp(20),dp(20),dp(20))}
        hero.addView(text("نسخه مرجع تعرفه‌های پزشکی",12f,Color.rgb(205,229,244),true))
        hero.addView(text("تعرفه‌های درمان ۱۴۰۵",23f,Color.WHITE,true).apply{setPadding(0,dp(8),0,dp(5))})
        hero.addView(text("جستجو، بررسی ارزش نسبی و محاسبات تخصصی در یک محیط یکپارچه",12f,Color.WHITE))
        val go=TextView(this).apply{text="جستجوی تعرفه  〈";textSize=13f;typeface=Typeface.DEFAULT_BOLD;gravity=Gravity.CENTER;setTextColor(navy);background=shape(Color.WHITE,12);setPadding(dp(15),dp(11),dp(15),dp(11));setOnClickListener{search()}}
        hero.addView(go,lp(-2,-2,0).apply{topMargin=dp(16)})
        content.addView(hero,lp(b=18))
        val stats=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        stats.addView(stat(data.size.toString(),"رکورد تعرفه","▤"),LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(7)})
        stats.addView(stat(favorites.size.toString(),"مورد ذخیره‌شده","☆"),LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(7)})
        content.addView(stats,lp(b=22))
        section("دسترسی سریع","ابزارهای پرکاربرد ارزیابی")
        val actions=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        actions.addView(shortcut("⌕","جستجوی بانک","کد، عنوان و شرح خدمت"){search()},LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(7)})
        actions.addView(shortcut("∑","محاسبه‌گر","جزء فنی و حرفه‌ای"){calculator()},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(7)})
        content.addView(actions,lp(b=18))
        section("شروع سریع")
        actionRow("جستجوی بانک تعرفه","مشاهده جزئیات و ارزش نسبی خدمات"){search()}
        actionRow("علاقه‌مندی‌های من","دسترسی به کدهای منتخب شما"){saved()}
        content.addView(text("MEDICA  |  مرجع تخصصی ارزیابی خدمات درمان",10f,muted).apply{gravity=Gravity.CENTER;setPadding(0,dp(20),0,dp(8))})
    }
    private fun stat(value:String,caption:String,icon:String)=card().apply{
        addView(text(icon,17f,cyan,true));addView(text(value,24f,navy,true).apply{setPadding(0,dp(5),0,0)});addView(text(caption,11f,muted))
    }
    private fun shortcut(icon:String,title:String,desc:String,click:()->Unit)=card().apply{
        addView(text(icon,22f,blue,true));addView(text(title,14f,navy,true).apply{setPadding(0,dp(8),0,dp(3))});addView(text(desc,10.5f,muted));setOnClickListener{click()}
    }
    private fun actionRow(title:String,desc:String,click:()->Unit){
        val row=card().apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        val labels=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        labels.addView(text(title,14f,navy,true));labels.addView(text(desc,11f,muted).apply{setPadding(0,dp(4),0,0)})
        row.addView(labels,LinearLayout.LayoutParams(0,-2,1f));row.addView(text("›",22f,blue,true));row.setOnClickListener{click()}
        content.addView(row,lp(b=9))
    }

    private fun search(){
        current="search";nav();content.removeAllViews();section("جستجوی تعرفه‌ها","جستجو در بانک اطلاعاتی سال ۱۴۰۵")
        val bar=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;background=shape(Color.WHITE,15);elevation=dp(2).toFloat();setPadding(dp(13),0,dp(13),0)}
        bar.addView(text("⌕",24f,blue,true))
        val input=EditText(this).apply{hint="کد، عنوان یا شرح خدمت...";textSize=14f;setSingleLine(true);background=null;setTextColor(ink);setHintTextColor(muted);textDirection=View.TEXT_DIRECTION_RTL;gravity=Gravity.CENTER_VERTICAL or Gravity.RIGHT}
        bar.addView(input,LinearLayout.LayoutParams(0,dp(54),1f));content.addView(bar,lp(b=12))
        val count=text("برای مشاهده نتایج، عبارت موردنظر را وارد کنید.",12f,muted);content.addView(count,lp(b=8))
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};content.addView(results)
        fun render(q:String){
            results.removeAllViews()
            if(q.isBlank()){count.text="جستجو بر اساس کد، عنوان یا شرح خدمت";return}
            val found=data.filter{it.code.contains(q)||it.title.contains(q,true)||it.description.contains(q,true)||it.feature.contains(q,true)}.take(100)
            count.text=found.size.toString()+" نتیجه (حداکثر ۱۰۰ مورد)"
            if(found.isEmpty())results.addView(empty("نتیجه‌ای پیدا نشد","املای عبارت یا کد تعرفه را بررسی کنید."))
            else found.forEach{tariffCard(results,it)}
        }
        input.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){render(s?.toString()?.trim()?: "")}
            override fun afterTextChanged(s:Editable?){}
        })
    }

    private fun empty(title:String,desc:String)=card().apply{
        gravity=Gravity.CENTER;addView(text("⌕",28f,cyan,true).apply{gravity=Gravity.CENTER})
        addView(text(title,15f,navy,true).apply{gravity=Gravity.CENTER;setPadding(0,dp(7),0,dp(4))})
        addView(text(desc,11f,muted).apply{gravity=Gravity.CENTER})
    }
    private fun tariffCard(parent:LinearLayout,t:Tariff){
        val box=card()
        val top=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        top.addView(TextView(this).apply{text="کد "+t.code;textSize=13f;setTextColor(blue);typeface=Typeface.DEFAULT_BOLD;background=shape(Color.rgb(235,245,252),9);setPadding(dp(10),dp(6),dp(10),dp(6))},LinearLayout.LayoutParams(0,-2,1f))
        val star=TextView(this).apply{text=if(favorites.contains(t.code))"★" else "☆";textSize=24f;setTextColor(Color.rgb(222,164,54));setOnClickListener{if(!favorites.add(t.code))favorites.remove(t.code);save();text=if(favorites.contains(t.code))"★" else "☆"}}
        top.addView(star);box.addView(top)
        box.addView(text(t.title,14f,navy,true).apply{setPadding(0,dp(10),0,dp(7))})
        box.addView(text("ارزش کل: "+fmt(t.total)+"  •  حرفه‌ای: "+fmt(t.professional)+"  •  فنی: "+fmt(t.technical),10.5f,muted))
        box.setOnClickListener{detail(t)};parent.addView(box,lp(b=9))
    }
    private fun save(){getSharedPreferences("medica",0).edit().putStringSet("favorites",HashSet(favorites)).apply()}
    private fun detail(t:Tariff){
        content.removeAllViews();section("جزئیات تعرفه","اطلاعات ثبت‌شده در بانک مرجع")
        val box=card();box.addView(text("کد تعرفه  "+t.code,14f,blue,true))
        box.addView(text(t.title,18f,navy,true).apply{setPadding(0,dp(12),0,dp(9))})
        if(t.description.isNotBlank())box.addView(text(t.description,12f,muted).apply{setPadding(0,0,0,dp(12))})
        box.addView(View(this).apply{setBackgroundColor(Color.rgb(229,235,242))},lp(h=dp(1),b=9))
        listOf("ارزش نسبی کل" to t.total,"جزء حرفه‌ای" to t.professional,"جزء فنی" to t.technical,"ارزش بیهوشی" to t.anesthesia).forEach{pair->
            val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
            row.addView(text(pair.first,13f,muted),LinearLayout.LayoutParams(0,-2,1f));row.addView(text(fmt(pair.second),14f,navy,true));box.addView(row,lp(b=10))
        }
        content.addView(box,lp(b=12))
        content.addView(button(if(favorites.contains(t.code))"حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها",true){
            if(!favorites.add(t.code))favorites.remove(t.code);save();detail(t)
        },lp(b=8))
        content.addView(button("بازگشت به جستجو",false){search()})
    }
    private fun saved(){
        current="fav";nav();content.removeAllViews();section("علاقه‌مندی‌های من","کدهای ذخیره‌شده برای دسترسی سریع")
        val list=data.filter{favorites.contains(it.code)}
        if(list.isEmpty())content.addView(empty("هنوز تعرفه‌ای ذخیره نشده","در صفحه جستجو، ستاره کنار هر تعرفه را انتخاب کنید."))
        else list.forEach{tariffCard(content,it)}
    }

    private fun input(hintText:String)=EditText(this).apply{
        hint=hintText;textSize=13f;setTextColor(ink);setHintTextColor(muted)
        inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        setSingleLine(true);background=shape(Color.WHITE,12);setPadding(dp(13),dp(12),dp(13),dp(12));textDirection=View.TEXT_DIRECTION_LTR
    }
    private fun calculator(){
        current="calc";nav();content.removeAllViews();section("محاسبه‌گر ارزش خدمات","محاسبه مبلغ بر اساس ارزش نسبی و نرخ هر واحد")
        val note=card();note.addView(text("روش محاسبه",14f,navy,true))
        note.addView(text("مبلغ هر جزء = ارزش نسبی × نرخ ریالی هر واحد × تعداد خدمت. مقادیر ارزش نسبی را از تعرفه انتخاب کنید.",11.5f,muted).apply{setPadding(0,dp(7),0,0)})
        content.addView(note,lp(b=14))
        val pv=input("ارزش نسبی جزء حرفه‌ای");val pr=input("نرخ ریالی هر واحد حرفه‌ای")
        val tv=input("ارزش نسبی جزء فنی");val tr=input("نرخ ریالی هر واحد فنی");val qty=input("تعداد خدمت (پیش‌فرض ۱)")
        listOf("ارزش نسبی حرفه‌ای" to pv,"نرخ حرفه‌ای" to pr,"ارزش نسبی فنی" to tv,"نرخ فنی" to tr,"تعداد" to qty).forEach{
            content.addView(text(it.first,11f,muted,true).apply{setPadding(0,dp(5),0,dp(4))});content.addView(it.second,lp(b=5))
        }
        val result=text("پس از ورود اطلاعات، دکمه محاسبه را انتخاب کنید.",12f,muted).apply{setPadding(0,dp(10),0,0)}
        val out=card();out.addView(text("نتیجه محاسبه",14f,navy,true));out.addView(result);content.addView(out,lp(b=12))
        content.addView(button("محاسبه مبلغ",true){
            val a=num(pv.text.toString());val b=num(pr.text.toString());val c=num(tv.text.toString());val d=num(tr.text.toString());val n=num(qty.text.toString())?:1.0
            if(a==null||b==null||c==null||d==null||n<=0){result.text="چهار مقدار ارزش نسبی و نرخ را وارد کنید؛ تعداد باید بیشتر از صفر باشد.";result.setTextColor(Color.rgb(190,72,66))}
            else{val p=a*b*n;val t=c*d*n;result.setTextColor(navy);result.text="مبلغ جزء حرفه‌ای: "+fmt(p.toString())+" ریال\nمبلغ جزء فنی: "+fmt(t.toString())+" ریال\nجمع کل: "+fmt((p+t).toString())+" ریال"}
        },lp(b=9))
        content.addView(button("پاک کردن اطلاعات",false){listOf(pv,pr,tv,tr,qty).forEach{it.text.clear()};result.text="پس از ورود اطلاعات، دکمه محاسبه را انتخاب کنید.";result.setTextColor(muted)})
    }
    private fun button(title:String,primary:Boolean,click:()->Unit,params:LinearLayout.LayoutParams=lp()):TextView=TextView(this).apply{
        text=title;textSize=14f;if(primary){setTextColor(Color.WHITE);typeface=Typeface.DEFAULT_BOLD;background=shape(blue,14)}else{setTextColor(blue);background=shape(Color.rgb(232,243,250),14)}
        gravity=Gravity.CENTER;setPadding(dp(15),dp(14),dp(15),dp(14));setOnClickListener{click()}
        layoutParams=params
    }
}
