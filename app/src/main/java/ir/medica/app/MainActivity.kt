package ir.medica.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.widget.*
import org.json.JSONArray
import java.text.NumberFormat
import java.util.Locale

private data class Tariff(val code:String,val feature:String,val title:String,val description:String,val total:String,val professional:String,val technical:String,val anesthesia:String)

class MainActivity : Activity() {
    private val navy=Color.rgb(16,42,67); private val blue=Color.rgb(22,119,184); private val bg=Color.rgb(245,248,252); private val ink=Color.rgb(34,49,63); private val muted=Color.rgb(105,122,139)
    private val data= mutableListOf<Tariff>(); private val favorites= mutableSetOf<String>()
    private lateinit var root: LinearLayout; private lateinit var content: LinearLayout; private var current="home"
    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()
    private fun fmt(v:String)=try { NumberFormat.getNumberInstance(Locale("en","US")).format(v.toDouble()) } catch(_:Exception){v}
    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState); window.statusBarColor=navy; window.navigationBarColor=navy
        try { val text=assets.open("tariffs_1405.json").bufferedReader().use{it.readText()}; val a=JSONArray(text); for(i in 0 until a.length()){val o=a.getJSONObject(i); data.add(Tariff(o.optString("code"),o.optString("feature"),o.optString("title"),o.optString("description"),o.optString("total"),o.optString("professional"),o.optString("technical"),o.optString("anesthesia"))) } } catch(_:Exception){}
        favorites.addAll(getSharedPreferences("medica",0).getStringSet("favorites", emptySet()) ?: emptySet()); buildShell(); showHome()
    }
    private fun shape(color:Int,r:Int=18):GradientDrawable=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat()}
    private fun tv(s:String,size:Float=14f,color:Int=ink,bold:Boolean=false):TextView=TextView(this).apply{ text=s; textSize=size; setTextColor(color); if(bold)setTypeface(null,Typeface.BOLD); gravity=Gravity.RIGHT; textDirection=View.TEXT_DIRECTION_RTL }
    private fun pad(v:View,l:Int=16,t:Int=12,r:Int=16,b:Int=12){v.setPadding(dp(l),dp(t),dp(r),dp(b))}
    private fun buildShell(){ root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(bg)}; setContentView(root)
        val header=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(navy);pad(this,20,18,20,18)}
        header.addView(tv("MEDICA",12f,Color.rgb(116,190,231),true)); header.addView(tv("مدیکا",25f,Color.WHITE,true)); header.addView(tv("سامانه جامع تعرفه و ارزیابی خدمات درمان",12f,Color.rgb(215,228,239)))
        root.addView(header); val scroll=ScrollView(this); content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;pad(this,16,16,16,18)}; scroll.addView(content); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val nav=LinearLayout(this).apply{setBackgroundColor(Color.WHITE);gravity=Gravity.CENTER; elevation=dp(8).toFloat()}; listOf("خانه" to "home","جستجو" to "search","محاسبه" to "calc","علاقه‌مندی" to "fav").forEach{(label,key)-> val b=TextView(this).apply{text=label;gravity=Gravity.CENTER;textSize=12f;setTextColor(navy);setPadding(0,dp(16),0,dp(16));setOnClickListener{when(key){"home"->showHome();"search"->showSearch();"calc"->showCalc();else->showFavorites()}}};nav.addView(b,LinearLayout.LayoutParams(0,-2,1f))}; root.addView(nav)
    }
    private fun section(s:String){content.addView(tv(s,19f,navy,true).apply{setPadding(0,dp(6),0,dp(12))})}
    private fun card():LinearLayout=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=shape(Color.WHITE,18);pad(this,16,15,16,15); elevation=dp(1).toFloat()}
    private fun action(label:String,desc:String,click:()->Unit){val c=card();c.addView(tv(label,16f,navy,true));c.addView(tv(desc,12f,muted).apply{setPadding(0,dp(5),0,dp(0))});c.setOnClickListener{click()};content.addView(c,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})}
    private fun showHome(){current="home";content.removeAllViews();section("داشبورد مدیکا");val welcome=card().apply{setBackground(GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,intArrayOf(navy,blue)).apply{cornerRadius=dp(20).toFloat()});addView(tv("بانک تعرفه‌های پزشکی ۱۴۰۵",18f,Color.WHITE,true));addView(tv("جستجو و بررسی کدها؛ بدون نیاز به اینترنت",12f,Color.WHITE).apply{setPadding(0,dp(8),0,0)})};content.addView(welcome,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(18)})
        val stats=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}; listOf("${data.size}" to "رکورد تعرفه","${favorites.size}" to "مورد منتخب").forEach{(n,l)->val c=card();c.gravity=Gravity.CENTER;c.addView(tv(n,23f,blue,true).apply{gravity=Gravity.CENTER});c.addView(tv(l,12f,muted).apply{gravity=Gravity.CENTER});stats.addView(c,LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(6)})};content.addView(stats);section("دسترسی سریع");action("جستجوی تعرفه","بر اساس کد، عنوان یا توضیحات",::showSearch);action("محاسبه تعرفه","محاسبه جزء حرفه‌ای و فنی با نرخ‌های قابل ورود",::showCalc);action("علاقه‌مندی‌ها","کدهای ذخیره‌شده برای دسترسی سریع",::showFavorites)
    }
    private fun showSearch() {
        current = "search"
        content.removeAllViews()
        section("جستجوی بانک تعرفه")
        val input = EditText(this).apply {
            hint = "کد یا عنوان یا شرح خدمت را وارد کنید"
            textSize = 14f
            setSingleLine(true)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = shape(Color.WHITE, 14)
            textDirection = View.TEXT_DIRECTION_RTL
        }
        content.addView(input, LinearLayout.LayoutParams(-1, -2))
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(results)
        fun render(query: String) {
            results.removeAllViews()
            if (query.isBlank()) return
            data.asSequence()
                .filter { it.code.contains(query) || it.title.contains(query, true) || it.description.contains(query, true) }
                .take(100)
                .forEach { addTariffCard(results, it) }
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                render(s?.toString()?.trim() ?: "")
            }
            override fun afterTextChanged(editable: Editable?) {}
        })
        input.requestFocus()
    }
    private fun addTariffCard(parent:LinearLayout,t:Tariff){val c=card();val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL};row.addView(tv(t.code,15f,blue,true),LinearLayout.LayoutParams(0,-2,1f));val fav=TextView(this).apply{text=if(favorites.contains(t.code))"★" else "☆";textSize=23f;setTextColor(Color.rgb(226,160,40));setOnClickListener{if(!favorites.add(t.code))favorites.remove(t.code);getSharedPreferences("medica",0).edit().putStringSet("favorites",favorites).apply();text=if(favorites.contains(t.code))"★" else "☆"}};row.addView(fav);c.addView(row);c.addView(tv(t.title,14f,ink,true).apply{setPadding(0,dp(7),0,dp(4))});c.addView(tv("ارزش کل: ${fmt(t.total)}  |  حرفه‌ای: ${fmt(t.professional)}  |  فنی: ${fmt(t.technical)}",11f,muted));c.setOnClickListener{showDetail(t)};parent.addView(c,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(9)})}
    private fun showDetail(t:Tariff){content.removeAllViews();section("جزئیات تعرفه");val c=card();c.addView(tv("کد ${t.code}",20f,blue,true));c.addView(tv(t.title,17f,navy,true).apply{setPadding(0,dp(12),0,dp(8))});if(t.description.isNotBlank())c.addView(tv(t.description,13f,muted).apply{setPadding(0,0,0,dp(14))});listOf("ارزش کل" to t.total,"جزء حرفه‌ای" to t.professional,"جزء فنی" to t.technical,"ارزش بیهوشی" to t.anesthesia).forEach{(k,v)->c.addView(tv("$k: ${fmt(v)}",14f,ink).apply{setPadding(0,dp(6),0,dp(6))})};content.addView(c);val b=Button(this).apply{text=if(favorites.contains(t.code))"حذف از علاقه‌مندی‌ها" else "افزودن به علاقه‌مندی‌ها";setOnClickListener{if(!favorites.add(t.code))favorites.remove(t.code);getSharedPreferences("medica",0).edit().putStringSet("favorites",favorites).apply();showDetail(t)}};content.addView(b)}
    private fun showFavorites(){current="fav";content.removeAllViews();section("علاقه‌مندی‌ها");val list=data.filter{favorites.contains(it.code)};if(list.isEmpty())content.addView(tv("هنوز موردی ذخیره نشده است.",14f,muted));list.forEach{addTariffCard(content,it)}}
    private fun showCalc() {
        current = "calc"
        content.removeAllViews()
        section("محاسبه تعرفه بر اساس ارزش نسبی")
        content.addView(tv("مبالغ پایه جزء حرفه‌ای و فنی در فایل مرجع درج نشده‌اند؛ نرخ‌ها را مطابق قرارداد یا دستورالعمل مورد استفاده وارد کنید.", 13f, muted))

        fun createNumberField(hintText: String): EditText {
            return EditText(this).apply {
                hint = hintText
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                setSingleLine(true)
                background = shape(Color.WHITE, 12)
                setPadding(dp(12), dp(9), dp(12), dp(9))
            }
        }

        val professionalRate = createNumberField("نرخ هر واحد جزء حرفه‌ای (ریال)")
        val technicalRate = createNumberField("نرخ هر واحد جزء فنی (ریال)")
        val quantity = createNumberField("تعداد خدمت (پیش‌فرض ۱)")
        listOf(professionalRate, technicalRate, quantity).forEach { field ->
            content.addView(field, LinearLayout.LayoutParams(-1, -2).apply {
                topMargin = dp(10)
            })
        }

        val output = tv("نتیجه محاسبه نمایش داده می‌شود.", 16f, navy, true).apply {
            setPadding(0, dp(18), 0, dp(12))
        }
        content.addView(output)

        val calculateButton = Button(this).apply {
            text = "محاسبه"
            setOnClickListener {
                try {
                    val professional = professionalRate.text.toString().toDouble()
                    val technical = technicalRate.text.toString().toDouble()
                    val count = quantity.text.toString().toDoubleOrNull() ?: 1.0
                    val professionalTotal = professional * count
                    val technicalTotal = technical * count
                    val grandTotal = professionalTotal + technicalTotal
                    output.text = "مبلغ جزء حرفه‌ای: ${fmt(professionalTotal.toString())} ریال\n" +
                        "مبلغ جزء فنی: ${fmt(technicalTotal.toString())} ریال\n" +
                        "جمع کل: ${fmt(grandTotal.toString())} ریال"
                } catch (_: Exception) {
                    output.text = "لطفاً نرخ حرفه‌ای و فنی را وارد کنید."
                }
            }
        }
        content.addView(calculateButton)
    }
}
