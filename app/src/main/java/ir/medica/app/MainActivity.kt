package ir.medica.app

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import kotlin.math.roundToLong

private data class Tariff(
    val code:String, val feature:String, val title:String, val description:String,
    val professional:Double, val technical:Double, val total:Double, val anesthesia:Double
) {
    private fun rounded(v:Double)=v.roundToLong()
    private fun governmentCoefficients():Pair<Double,Double>{
        val n=code.toIntOrNull()?:return 553500.0 to 1140000.0
        // Exact coefficient groups from the 1405 government tariff worksheet.
        val labAndSelected = (n in 800020..806999) || (n in 810020..810999) ||
            (n in 881000..881999) || n in setOf(900000,900005,900010,900015,900016,900470)
        if(labAndSelected) return 790000.0 to 1630000.0
        val specialTechnical = n in setOf(900146,900150,900153,900440,900445,900450,900455,900475,900476,900477,900480,900485,900490,900495,900500,900501,900502,900505,900506,900510,900515,900520,900525,900526,900527,900530,900535,900540,900541,900542,900545,900546,900550,900555,900556,900560,900565,900570,900575,900580,900581,900585,900590,900591,900595,900600,900605,900610,900620,900621,900625,900626,901255,901260,901265,901270,901275,901285,901290,901295,901300,901302,901305,901310,901311,901640,901645,901646,901647,901650,901655,901656,901660,901662,901665,901670,901673,901675,901676,901677,901680,901683,901685,901690,901691,901692,901693,901694,901695,901696,901697,901698,901699,901700,901705,901706,901710,901711,901715,901720,901725,901820,901825,901826,901827)
        if(specialTechnical) return 790000.0 to 1140000.0
        return 553500.0 to 1140000.0
    }
    private fun governmentRaw():Double{
        val (professionalRate,technicalRate)=governmentCoefficients()
        return professional*professionalRate+technical*technicalRate
    }
    fun government()=rounded(governmentRaw())
    // Laboratory basic-insurance share: 70% of the government tariff,
    // explicitly confirmed by the user for Medica's independent calculation logic.
    fun baseShare()=if(special()!=null) governmentBaseShare() else rounded(governmentRaw()*0.70)
    // The government worksheet lists code-specific patient franchise rates.
    private fun governmentCopayRatio():Double {
        val n=code.toIntOrNull()?:return 0.30
        return if(n in setOf(
            970045,970050,970055,970090,970096,970097,970098,
            978000,978005,978010,978015,979000,979005,979010,979015,
            979020,979025,979030,979060,979070,979080
        )) 0.70 else 0.30
    }
    fun governmentCopay()=special()?.get(6)?.let{rounded(it.toDouble()*governmentCopayRatio())} ?: rounded(governmentRaw()*governmentCopayRatio())
    fun governmentBaseShare()=baseShareOverrides[code] ?: (government()-governmentCopay())
    private fun special():LongArray?=visitRates[code]
    fun privateRate():Long = special()?.get(0) ?: rounded(professional*(if(code.toIntOrNull()!=null && code.toInt()>=978010) 1040000.0 else 1850000.0)+technical*(if(code.toIntOrNull()!=null && code.toInt()>=978010) 4450000.0 else 5100000.0))
    fun charityRate():Long = special()?.get(2) ?: rounded(professional*1850000.0+technical*4340000.0)
    fun publicRate():Long = special()?.get(4) ?: rounded(professional*1850000.0+technical*2060000.0)
    fun governmentRate():Long = special()?.get(6) ?: government()
    fun rate(facility:Int):Long=when(facility){0->privateRate();1->charityRate();2->publicRate();else->governmentRate()}
    fun supplementary(facility:Int):Long=when(facility){0->special()?.get(1) ?: privateRate()-baseShare();1->special()?.get(3) ?: charityRate()-baseShare();2->special()?.get(5) ?: publicRate()-baseShare();else->0L}
    companion object {
        // Exact amounts from the workbook's dedicated outpatient-visit table (18 codes).
        // Confirmed basic-insurance share overrides for outpatient services.
        // Physiotherapy routine code 901645: 921,200 IRR, as confirmed by the user.
        private val baseShareOverrides:Map<String,Long> = mapOf("901645" to 921200L)
        private val visitRates:Map<String,LongArray> = mapOf(
            "970000" to longArrayOf(3577000,2674315,3242000,2339315,2382000,1479315,1289550),
            "970005" to longArrayOf(3577000,2674315,3242000,2339315,2382000,1479315,1289550),
            "970010" to longArrayOf(3577000,2674315,3242000,2339315,2382000,1479315,1289550),
            "970015" to longArrayOf(4987000,3730990,4518000,3261990,3314000,2057990,1794300),
            "970020" to longArrayOf(4987000,3730990,4518000,3261990,3314000,2057990,1794300),
            "970025" to longArrayOf(4987000,3730990,4518000,3261990,3314000,2057990,1794300),
            "970030" to longArrayOf(5952000,4422465,5416000,3886465,4040000,2510465,2185050),
            "970035" to longArrayOf(5952000,4422465,5416000,3886465,4040000,2510465,2185050),
            "970040" to longArrayOf(5952000,4422465,5416000,3886465,4040000,2510465,2185050),
            "970045" to longArrayOf(6813000,5048685,6210000,4445685,4662000,2897685,2520450),
            "970050" to longArrayOf(2924000,2178605,2656000,1910605,1968000,1222605,1064850),
            "970055" to longArrayOf(2493500,1865495,2259000,1630995,1657000,1028995,897150),
            "970090" to longArrayOf(6813000,5048685,6210000,4445685,4662000,2897685,2520450),
            "970096" to longArrayOf(7645000,5570725,7042000,4967725,5494000,3419725,2963250),
            "970097" to longArrayOf(9500000,6992600,8696000,6188600,6632000,4124600,3582000),
            "970098" to longArrayOf(1306000,991420,1172000,857420,828000,513420,449400),
            "978000" to longArrayOf(2375000,1748150,2174000,1547150,1658000,1031150,895500),
            "978005" to longArrayOf(416000,261020,416000,261020,416000,261020,221400),
            "901620" to longArrayOf(925000,648500,925000,648500,925000,648500,395000),
            "901625" to longArrayOf(3940000,3030700,3408000,2498700,1812000,902700,1299000),
            "901645" to longArrayOf(4540000,3413000,4084000,2957000,2716000,1589000,1610000),
            "901646" to longArrayOf(2920000,2238900,2540000,1858900,1400000,718900,973000),
            "901660" to longArrayOf(10240000,7754300,9100000,6614300,5680000,3194300,3551000),
            "901662" to longArrayOf(1665000,1167300,1665000,1167300,1665000,1167300,711000),
            "901665" to longArrayOf(12790000,9733800,11270000,8213800,6710000,3653800,4366000),
            "901670" to longArrayOf(15340000,11713300,13440000,9813300,7740000,4113300,5181000),
            "901680" to longArrayOf(7690000,5774800,6930000,5014800,4650000,2734800,2736000),
            "901685" to longArrayOf(8430000,6293600,7670000,5533600,5390000,3253600,3052000),
            "901690" to longArrayOf(4770000,3535900,4390000,3155900,3250000,2015900,1763000)
        )
    }
}

private data class BasketLine(val tariff:Tariff,var quantity:Int)

class MainActivity : Activity() {
    private val navy=Color.rgb(16,42,67)
    private val blue=Color.rgb(25,117,184)
    private val cyan=Color.rgb(67,174,207)
    private val page=Color.rgb(245,248,252)
    private val ink=Color.rgb(34,49,63)
    private val muted=Color.rgb(111,127,144)
    private val data= mutableListOf<Tariff>()
    private val searchIndex= mutableMapOf<String,String>()
    private val mainHandler=Handler(Looper.getMainLooper())
    private val loader=java.util.concurrent.Executors.newSingleThreadExecutor()
    private var dataReady=false
    private val favorites= mutableSetOf<String>()
    private val basket= linkedMapOf<String,BasketLine>()
    private val physioBasket= linkedMapOf<String,BasketLine>()
    private val labBasket= linkedMapOf<String,BasketLine>()
    private var physioFranchisePercent=0.0
    private lateinit var root:LinearLayout
    private lateinit var content:LinearLayout
    private lateinit var bottom:LinearLayout
    private var current="home"
    private var facility=0
    private val facilityNames=listOf("خصوصی","خیریه","عمومی غیردولتی","دولتی")

    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun fmt(v:Long)=NumberFormat.getNumberInstance(Locale.US).format(v)
    private fun fmt(v:Double)=NumberFormat.getNumberInstance(Locale.US).format(v)
    private fun num(v:String):Double?=v.replace("۰","0").replace("۱","1").replace("۲","2").replace("۳","3").replace("۴","4").replace("۵","5").replace("۶","6").replace("۷","7").replace("۸","8").replace("۹","9").replace(",","").trim().toDoubleOrNull()
    private fun shape(color:Int,r:Int=18)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat()}
    private fun blend(a:Int,b:Int)=GradientDrawable(GradientDrawable.Orientation.TL_BR,intArrayOf(a,b)).apply{cornerRadius=dp(22).toFloat()}
    private fun text(s:String,size:Float=14f,color:Int=ink,bold:Boolean=false)=TextView(this).apply{
        text=s;textSize=size;setTextColor(color)
        typeface=Typeface.create("sans-serif",if(bold) Typeface.BOLD else Typeface.NORMAL)
        textLocale=Locale("fa")
        gravity=Gravity.RIGHT or Gravity.CENTER_VERTICAL
        textDirection=View.TEXT_DIRECTION_RTL
        layoutDirection=View.LAYOUT_DIRECTION_RTL
        textAlignment=View.TEXT_ALIGNMENT_VIEW_START
        includeFontPadding=true
        setLineSpacing(dp(2).toFloat(),1.0f)
    }
    private fun lp(w:Int=-1,h:Int=-2,b:Int=0)=LinearLayout.LayoutParams(w,h).apply{if(b>0)bottomMargin=dp(b)}
    private fun card()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=shape(Color.WHITE,19);setPadding(dp(16),dp(15),dp(16),dp(15));elevation=dp(2).toFloat()}

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.statusBarColor=navy;window.navigationBarColor=Color.WHITE
        window.decorView.layoutDirection=View.LAYOUT_DIRECTION_RTL
        favorites.addAll(getSharedPreferences("medica",0).getStringSet("favorites",emptySet())?:emptySet())
        shell()
        loadingState()
        loader.execute {
            var loadError=false
            try {
                val a=JSONArray(assets.open("tariffs_1405.json").bufferedReader().use{it.readText()})
                val loaded=ArrayList<Tariff>(a.length())
                for(i in 0 until a.length()){
                    val o=a.getJSONObject(i)
                    loaded.add(Tariff(o.optString("code"),o.optString("feature"),o.optString("title"),o.optString("description"),
                        o.optDouble("professional"),o.optDouble("technical"),o.optDouble("total"),o.optDouble("anesthesia")))
                }
                data.addAll(loaded)
                loaded.forEach { t -> searchIndex[t.code]=normalizeSearch(listOf(t.code,t.title,t.description,t.feature).joinToString(" ")) }
            } catch(e:Exception) { loadError=true }
            mainHandler.post {
                dataReady=!loadError
                if(loadError) {
                    content.removeAllViews()
                    content.addView(empty("بارگذاری بانک تعرفه ناموفق بود","برنامه را دوباره اجرا کنید."))
                } else home()
            }
        }
    }
    private fun confirmExit(){
        android.app.AlertDialog.Builder(this)
            .setTitle("خروج از Medica")
            .setMessage("آیا مطمئن هستید که می‌خواهید از برنامه خارج شوید؟")
            .setNegativeButton("ادامه کار",null)
            .setPositiveButton("خروج"){_,_->finish()}
            .show()
    }
    @Suppress("DEPRECATION")
    override fun onBackPressed(){
        if(current!="home") home() else confirmExit()
    }
    private fun loadingState(){
        content.removeAllViews()
        val panel=card().apply {
            gravity=Gravity.CENTER
            addView(text("در حال آماده‌سازی بانک تعرفه‌ها",15f,navy,true).apply{gravity=Gravity.CENTER})
            addView(text("لطفاً چند لحظه صبر کنید",12f,muted).apply{gravity=Gravity.CENTER;setPadding(0,dp(8),0,0)})
        }
        content.addView(panel,lp(b=12))
    }
    private fun shell(){
        root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(page)}
        setContentView(root)
        // Keep header order left-to-right so the exit control stays on the physical left in Persian RTL.
        val head=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;layoutDirection=View.LAYOUT_DIRECTION_LTR;gravity=Gravity.CENTER_VERTICAL;setBackgroundColor(navy);setPadding(dp(18),dp(13),dp(18),dp(13))}
        head.addView(ImageView(this).apply{
            setImageResource(R.drawable.ic_exit_power)
            contentDescription="خروج از برنامه"
            scaleType=ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(10),dp(10),dp(10),dp(10))
            setOnClickListener{confirmExit()}
        },lp(dp(48),dp(48)))
        val brand=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER}
        brand.addView(text("MEDICA",16f,Color.WHITE,true).apply{gravity=Gravity.CENTER})
        brand.addView(text("سامانه تخصصی تعرفه و ارزیابی درمان",10.5f,Color.rgb(190,211,228)).apply{gravity=Gravity.CENTER})
        head.addView(brand,LinearLayout.LayoutParams(0,-2,1f))
        head.addView(ImageView(this).apply{setImageResource(R.drawable.ic_medica_logo);scaleType=ImageView.ScaleType.FIT_CENTER},lp(dp(48),dp(48)))
        root.addView(head)
        val scroll=ScrollView(this).apply{isFillViewport=true;clipToPadding=false}
        content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(17),dp(19),dp(17),dp(22))}
        scroll.addView(content);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        bottom=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER;background=shape(Color.WHITE,0);elevation=dp(10).toFloat();setPadding(dp(5),dp(7),dp(5),dp(7))}
        root.addView(bottom,lp());nav()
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
    private data class HomeCategory(val title:String,val subtitle:String,val icon:String,val keywords:List<String>,val mode:String,val tint:Int)
    // Clinical grouping is based on service text, not the first digit of a tariff code.
    private val homeCategories by lazy { listOf(
        HomeCategory("قلب و عروق","قلب، عروق و گردش خون","♥",listOf("قلب","عروق","کرونر","اکو","نوار قلب","آنژیو"),"keywords",Color.rgb(190,75,91)),
        HomeCategory("تنفسی","ریه و راه‌های هوایی","◉",listOf("ریه","تنفس","برونش","ریوی","اسپیرومتری","پلور"),"keywords",Color.rgb(55,145,166)),
        HomeCategory("گوارش","مری، معده، روده و کبد","胃",listOf("گوارش","مری","معده","روده","کولون","کبد","صفرا","آندوسکوپی","کولونوسکوپی"),"keywords",Color.rgb(190,132,65)),
        HomeCategory("کلیه و ادراری","کلیه، مثانه و مجاری ادرار","♧",listOf("کلیه","ادرار","مثانه","پروستات","حالب","سنگ کلیه","دیالیز"),"keywords",Color.rgb(70,143,112)),
        HomeCategory("مغز و اعصاب","مغز، اعصاب و ستون فقرات","✥",listOf("مغز","اعصاب","نورولوژی","نوار عصب","نوار مغز","نخاع","سیاتیک"),"keywords",Color.rgb(124,105,181)),
        HomeCategory("غدد و متابولیسم","تیروئید، دیابت و هورمون‌ها","⬡",listOf("غدد","تیروئید","دیابت","هورمون","متابولیسم","پاراتیروئید"),"keywords",Color.rgb(150,115,72)),
        HomeCategory("استخوان و عضلات","ارتوپدی، مفاصل و تاندون","🦴",listOf("استخوان","ارتوپدی","مفصل","عضله","تاندون","رباط","شکستگی","دیسک","زانو","شانه"),"keywords",Color.rgb(124,105,181)),
        HomeCategory("پوست و بافت نرم","پوست، مو و ضایعات سطحی","✚",listOf("پوست","مو","ناخن","ضایعه پوستی","بافت نرم","زخم","سوختگی"),"keywords",Color.rgb(179,91,117)),
        HomeCategory("گوش، حلق و بینی","شنوایی، سینوس و راه هوایی فوقانی","耳",listOf("گوش","حلق","بینی","سینوس","شنوایی","لوزه","حنجره","ادیومتری"),"keywords",Color.rgb(52,142,151)),
        HomeCategory("چشم","بینایی، شبکیه و قرنیه","◉",listOf("چشم","شبکیه","قرنیه","عدسی","گلوکوم","بینایی","OCT","فوندوس"),"keywords",Color.rgb(65,130,180)),
        HomeCategory("دهان و فک","دندان، دهان و فک و صورت","◉",listOf("دهان","دندان","فک","لثه","ارتودنسی","ایمپلنت"),"keywords",Color.rgb(198,133,61)),
        HomeCategory("زنان و زایمان","بارداری، رحم و تخمدان","♀",listOf("زنان","رحم","تخمدان","بارداری","زایمان","مامایی","پستان"),"keywords",Color.rgb(177,95,137)),
        HomeCategory("تصویربرداری","رادیولوژی، سونوگرافی، CT و MRI","▧",listOf("رادیوگرافی","سونوگرافی","سی تی","ct","mri","تصویربرداری","ماموگرافی","داپلر"),"prefix7",Color.rgb(39,132,190)),
        HomeCategory("آزمایشگاه","آزمایش‌ها و خدمات تشخیصی","⚗",listOf("آزمایش","کشت","سرولوژی","هماتولوژی","بیوشیمی","pcr","cbc"),"prefix8",Color.rgb(45,151,128)),
        HomeCategory("ویزیت","پزشک عمومی، متخصص و فوق‌تخصص","🩺",emptyList(),"visit",Color.rgb(25,117,184)),
        HomeCategory("سایر خدمات درمانی","تزریقات، توانبخشی و خدمات متفرقه","✚",listOf("تزریق","فیزیوتراپی","توانبخشی","پانسمان","سرم","لیزر"),"prefix9",Color.rgb(201,119,63))
    ) }
    private fun home(){
        current="home";nav();content.removeAllViews()
        val hero=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=blend(navy,blue);setPadding(dp(19),dp(17),dp(19),dp(17))}
        hero.addView(text("به Medica خوش آمدید",12f,Color.rgb(205,229,244),true))
        hero.addView(text("تعرفه‌های درمان ۱۴۰۵",22f,Color.WHITE,true).apply{setPadding(0,dp(5),0,dp(5))})
        hero.addView(text("برای پیدا کردن خدمت، از دسته‌بندی‌های زیر شروع کنید.",12f,Color.WHITE))
        content.addView(hero,lp(b=10))
        val smartSearch=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;background=shape(Color.WHITE,15);setPadding(dp(14),dp(13),dp(14),dp(13));elevation=dp(2).toFloat();setOnClickListener{search()}}
        smartSearch.addView(text("⌕",25f,blue,true),lp(dp(38),dp(42)))
        val searchLabels=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        searchLabels.addView(text("جستجوی هوشمند تعرفه‌ها",14f,navy,true))
        searchLabels.addView(text("نام خدمت، کد یا عبارت طبیعی؛ مثل ویزیت عمومی بالای ۱۵ سال",10.5f,muted).apply{setPadding(0,dp(3),0,0)})
        smartSearch.addView(searchLabels,LinearLayout.LayoutParams(0,-2,1f))
        smartSearch.addView(text("‹",24f,blue,true))
        content.addView(smartSearch,lp(b=17))
        section("دسته‌بندی خدمات پزشکی","جستجو بر اساس گروه خدمت؛ حتی بدون دانستن کد")
        val grid=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        homeCategories.chunked(2).forEach { pair ->
            val line=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
            pair.forEach { cat ->
                line.addView(categoryTile(cat){openCategory(cat)},LinearLayout.LayoutParams(0,-2,1f).apply{
                    if(line.childCount==0) marginEnd=dp(6) else marginStart=dp(6)
                })
            }
            if(pair.size==1) line.addView(View(this),LinearLayout.LayoutParams(0,dp(1),1f))
            grid.addView(line,lp(b=9))
        }
        content.addView(grid,lp(b=13))
        section("محاسبات و ابزارها")
        val tools=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        tools.addView(toolTile("∑","محاسبه تعرفه","چند خدمت و نوع مرکز"){calculator()},LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(5)})
        tools.addView(toolTile("◈","ضرایب و تعرفه‌ها","راهنمای انواع مراکز"){tariffGuide()},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(5)})
        content.addView(tools,lp(b=10))
        val focusedTools=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        focusedTools.addView(toolTile("✚","محاسبه‌گر فیزیوتراپی","جلسات، نواحی و خدمات توانبخشی"){physioCalculator()},LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(5)})
        focusedTools.addView(toolTile("⚗","محاسبه‌گر آزمایشگاه","ورود گروهی کد و اختصار آزمایش"){labCalculator()},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(5)})
        content.addView(focusedTools,lp(b=10))
        val shortcuts=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
        shortcuts.addView(button("⌕  جستجوی همه خدمات",false){search()},LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(5)})
        shortcuts.addView(button("درباره Medica",false){about()},LinearLayout.LayoutParams(0,-2,1f).apply{marginStart=dp(5)})
        content.addView(shortcuts)
    }
    private fun categoryTile(cat:HomeCategory,click:()->Unit)=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL;background=shape(Color.WHITE,17);setPadding(dp(12),dp(12),dp(12),dp(12))
        elevation=dp(2).toFloat();minimumHeight=dp(116);gravity=Gravity.CENTER
        addView(TextView(this@MainActivity).apply{
            text=cat.icon;textSize=27f;gravity=Gravity.CENTER;setTextColor(cat.tint)
            background=shape(Color.rgb(239,245,250),16);setPadding(dp(12),dp(8),dp(12),dp(8))
        },lp(dp(54),dp(50),8))
        addView(text(cat.title,13f,navy,true).apply{gravity=Gravity.CENTER;textAlignment=View.TEXT_ALIGNMENT_CENTER})
        addView(text(cat.subtitle,10f,muted).apply{gravity=Gravity.CENTER;textAlignment=View.TEXT_ALIGNMENT_CENTER;setPadding(0,dp(4),0,0)})
        setOnClickListener{click()}
    }
    private fun toolTile(icon:String,title:String,subtitle:String,click:()->Unit)=LinearLayout(this).apply{
        orientation=LinearLayout.VERTICAL;background=shape(Color.WHITE,16);setPadding(dp(13),dp(13),dp(13),dp(13))
        elevation=dp(1).toFloat()
        addView(text(icon,24f,blue,true).apply{gravity=Gravity.CENTER})
        addView(text(title,13f,navy,true).apply{gravity=Gravity.CENTER;textAlignment=View.TEXT_ALIGNMENT_CENTER;setPadding(0,dp(6),0,dp(3))})
        addView(text(subtitle,10f,muted).apply{gravity=Gravity.CENTER;textAlignment=View.TEXT_ALIGNMENT_CENTER})
        setOnClickListener{click()}
    }
    private fun openCategory(cat:HomeCategory){
        current="search";nav();content.removeAllViews()
        section(cat.title,"خدمات مرتبط با این گروه؛ دسته‌بندی بر اساس عنوان و شرح خدمت")
        val input=searchInput("جستجو در این گروه...")
        content.addView(input,lp(b=9))
        val count=text("",11f,muted);content.addView(count,lp(b=8))
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};content.addView(results)
        fun inCategory(t:Tariff):Boolean = when(cat.mode){
            "visit" -> t.code.startsWith("970") || t.code.startsWith("978")
            in listOf("chapter1","chapter2","chapter3","chapter4","chapter5","chapter6") -> t.code.startsWith(cat.mode.removePrefix("chapter"))
            "prefix7" -> t.code.startsWith("7")
            "prefix8" -> t.code.startsWith("8")
            "prefix9" -> t.code.startsWith("9") && !t.code.startsWith("970") && !t.code.startsWith("978")
            else -> {
                val hay=normalizeSearch(t.title+" "+t.feature)
                cat.keywords.any { key -> hay.contains(normalizeSearch(key)) }
            }
        }
        fun render(q:String){
            results.removeAllViews()
            val normalizedQuery=normalizeSearch(q).replace(" ","")
            // Common laboratory abbreviations must resolve in the category search too,
            // not only inside the dedicated laboratory calculator.
            val labAliasCodes=if(cat.mode=="prefix8") when(normalizedQuery){
                "fbs","fastingbloodsugar","fastingglucose","قندناشتا","قندخونناشتا","گلوکزناشتا" -> listOf("800400")
                else -> emptyList()
            } else emptyList()
            val found=if(labAliasCodes.isNotEmpty()) data.filter{it.code in labAliasCodes}
                else data.asSequence().filter{inCategory(it)}.filter{q.isBlank() || matches(it,q)}.take(100).toList()
            count.text=if(q.isBlank()) "نمایش حداکثر ۱۰۰ خدمت مرتبط" else "${found.size} نتیجه"
            if(found.isEmpty())results.addView(empty("خدمتی پیدا نشد","عبارت دیگری را جستجو کنید یا از جستجوی همه خدمات استفاده کنید."))
            else found.forEach{tariffCard(results,it)}
        }
        render("")
        var pending:Runnable?=null
        input.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){
                pending?.let{mainHandler.removeCallbacks(it)}
                val q=s?.toString()?.trim().orEmpty()
                val task=Runnable{render(q)}
                pending=task;mainHandler.postDelayed(task,160)
            }
            override fun afterTextChanged(s:Editable?){}
        })
        content.addView(button("جستجو در همه تعرفه‌ها",true){search()}.apply{layoutParams=lp(-1,-2,0).apply{topMargin=dp(10)}})
        content.addView(button("بازگشت به داشبورد",false){home()}.apply{layoutParams=lp(-1,-2,0).apply{topMargin=dp(8)}})
    }
    private fun tariffGuide(){
        current="home";nav();content.removeAllViews()
        section("ضرایب و تعرفه‌ها","راهنمای محاسبه بر اساس نوع مرکز درمانی")
        val descriptions=listOf(
            "خصوصی" to "محاسبه بر اساس ضرایب و مبالغ تعرفه بخش خصوصی؛",
            "خیریه" to "تعرفه مراکز خیریه با ضرایب و مبالغ مستقل؛",
            "عمومی غیردولتی" to "تعرفه مراکز عمومی غیردولتی؛",
            "دولتی" to "محاسبه جزء حرفه‌ای و فنی، سهم بیمه پایه و فرانشیز طبق کد خدمت."
        )
        descriptions.forEach{(name,desc)->actionRow(name,desc){facility=facilityNames.indexOf(name);calculator()}}
        content.addView(text("مبلغ هر خدمت با توجه به کد، ارزش نسبی، جزء حرفه‌ای، جزء فنی و نوع مرکز محاسبه می‌شود. برای مشاهده مبلغ دقیق، خدمت را در بخش محاسبه انتخاب کنید.",12f,muted).apply{setPadding(0,dp(8),0,dp(14))})
        content.addView(button("ورود به محاسبه تعرفه",true){calculator()})
        content.addView(button("بازگشت به داشبورد",false){home()}.apply{layoutParams=lp(-1,-2,0).apply{topMargin=dp(8)}})
    }
    private fun about(){
        current="home";nav();content.removeAllViews()
        section("درباره Medica","سامانه تخصصی جستجو و محاسبه تعرفه خدمات درمانی")
        val box=card()
        box.addView(text("MEDICA",22f,navy,true))
        box.addView(text("نسخه ۱.۲.۰",12f,blue,true).apply{setPadding(0,dp(5),0,dp(10))})
        box.addView(text("Medica با هدف دسترسی سریع، دقیق و آفلاین به اطلاعات تعرفه‌های درمانی و محاسبه مبالغ خدمات طراحی شده است.",13f,ink))
        box.addView(text("مالک و صاحب امتیاز",12f,muted,true).apply{setPadding(0,dp(18),0,dp(4))})
        box.addView(text("عادل اژدری",15f,navy,true))
        box.addView(text("بانک اطلاعاتی: تعرفه‌های مرجع سال ۱۴۰۵",11f,muted).apply{setPadding(0,dp(14),0,0)})
        content.addView(box,lp(b=12))
        content.addView(button("بازگشت به خانه",true){home()})
    }
    private fun stat(value:String,caption:String)=card().apply{
        addView(text(value,24f,navy,true).apply{setPadding(0,dp(4),0,dp(4))});addView(text(caption,11f,muted))
    }
    private fun actionRow(title:String,desc:String,click:()->Unit){
        val row=card().apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        val labels=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        labels.addView(text(title,14f,navy,true));labels.addView(text(desc,11f,muted).apply{setPadding(0,dp(4),0,0)})
        row.addView(labels,LinearLayout.LayoutParams(0,-2,1f));row.addView(text("›",22f,blue,true));row.setOnClickListener{click()}
        content.addView(row,lp(b=9))
    }
    private fun empty(title:String,desc:String)=card().apply{
        gravity=Gravity.CENTER;addView(text("⌕",28f,cyan,true).apply{gravity=Gravity.CENTER})
        addView(text(title,15f,navy,true).apply{gravity=Gravity.CENTER;setPadding(0,dp(7),0,dp(4))})
        addView(text(desc,11f,muted).apply{gravity=Gravity.CENTER})
    }
    private fun save(){getSharedPreferences("medica",0).edit().putStringSet("favorites",HashSet(favorites)).apply()}
    // Normalize Persian/Arabic text for reliable search regardless of keyboard or Unicode form.
    private fun normalizeSearch(value:String):String {
        val normalized=value
            .replace('ي','ی').replace('ى','ی').replace('ئ','ی')
            .replace('ك','ک')
            .replace('أ','ا').replace('إ','ا').replace('آ','ا').replace('ٱ','ا')
            .replace('ؤ','و').replace('ة','ه')
            .replace('۰','0').replace('۱','1').replace('۲','2').replace('۳','3').replace('۴','4')
            .replace('۵','5').replace('۶','6').replace('۷','7').replace('۸','8').replace('۹','9')
            .replace('٠','0').replace('١','1').replace('٢','2').replace('٣','3').replace('٤','4')
            .replace('٥','5').replace('٦','6').replace('٧','7').replace('٨','8').replace('٩','9')
        return normalized.lowercase(Locale.ROOT)
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u0640]"), "")
            .replace("\u200c","").replace("\u200d","")
            .replace(Regex("[\\u200e\\u200f\\u202a-\\u202e]"), "")
            .replace(Regex("[\\s\\u00a0]+"), " ")
            .trim()
    }
    // Offline Persian intent recognition: map common clinical phrases to verified tariff codes.
    private fun semanticCodes(query:String):Set<String> {
        val q=normalizeSearch(query).replace("ي","ی").replace("ك","ک")
            .replace("‌"," ").replace(Regex("\\s+")," ")
        val codes=linkedSetOf<String>()
        val gpContext = q.contains("عمومی") || q.contains("پزشک") || q.contains("ویزیت") ||
            q.contains("بالای") || q.contains("بیش از") || q.contains("۱۵") || q.contains("15")
        val over15 = (q.contains("بالای") || q.contains("بیش از") || q.contains("بیشتر از")) &&
            (q.contains("15") || q.contains("۱۵") || q.contains("پانزده"))
        if(over15 && gpContext) {
            codes.add("970000")
            codes.add("978005")
        }
        val under12 = (q.contains("زیر") || q.contains("کمتر از") || q.contains("زیرِ")) &&
            (q.contains("12") || q.contains("۱۲") || q.contains("دوازده"))
        if(under12) {
            codes.add("978000")
            if(q.contains("فوق تخصص") || q.contains("فوق‌تخصص")) codes.add("970030")
            else if(q.contains("فلوشیپ")) codes.add("970035")
            else if(q.contains("متخصص") || q.contains("کودک") || q.contains("اطفال") || q.contains("ویزیت")) codes.add("970015")
        }
        return codes
    }
    private fun semanticDescription(query:String):String {
        val codes=semanticCodes(query)
        return when {
            "978005" in codes -> "تشخیص عبارت: ویزیت پزشک عمومی با سابقه بیش از ۱۵ سال؛ کد پایه 970000 و کد الحاقی 978005"
            "978000" in codes -> "تشخیص عبارت: ویزیت بیمار زیر ۱۲ سال؛ کد الحاقی 978000 به‌همراه کد ویزیت مرتبط"
            else -> ""
        }
    }
    private fun matches(t:Tariff, query:String):Boolean {
        val q=normalizeSearch(query)
        if(q.isBlank()) return false
        val labQuery=q.replace(" ","")
        val exactLabCodes=labAliasMap[labQuery]
        if(exactLabCodes?.contains(t.code)==true) return true
        val latinOnly=labQuery.all { it in 'a'..'z' || it in '0'..'9' }
        val minLabLength=if(latinOnly) 3 else 2
        if(labQuery.length>=minLabLength && labAliasMap.any { (alias,codes) ->
                alias.length>=minLabLength && (alias.startsWith(labQuery) || labQuery.startsWith(alias)) && t.code in codes
            }) return true
        if(t.code in semanticCodes(query)) return true
        val marked=q.contains('+') || q.contains('#')
        val term=q.replace("+","").replace("#","").replace(" ","")
        if(term.isBlank()) return false
        if(marked) return t.code.contains(term) && (t.feature.contains('+') || t.feature.contains('#'))
        return normalizeSearch(t.code).contains(term) || (searchIndex[t.code]?.contains(q) == true)
    }
    private fun search(){
        current="search";nav();content.removeAllViews();section("جستجوی تعرفه‌ها","جستجو در بانک اطلاعاتی سال ۱۴۰۵")
        if(!dataReady){content.addView(empty("بانک تعرفه در حال آماده‌سازی است","چند لحظه دیگر دوباره تلاش کنید."));return}
        val input=searchInput("کد، عنوان یا شرح خدمت...");content.addView(input,lp(b=10))
        val count=text("برای مشاهده نتایج، عبارت موردنظر را وارد کنید.",12f,muted);content.addView(count,lp(b=8))
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};content.addView(results)
        var pending:Runnable?=null
        input.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,countChanged:Int){
                val q=s?.toString()?.trim().orEmpty()
                pending?.let{mainHandler.removeCallbacks(it)}
                results.removeAllViews()
                if(q.isBlank()){count.text="جستجو بر اساس کد، عنوان یا شرح خدمت";return}
                val task=Runnable {
                    val found=data.asSequence().filter{matches(it,q)}.take(40).toList()
                    val intent=semanticDescription(q)
                    count.text=if(intent.isNotEmpty()) "${found.size} نتیجه  •  $intent" else "${found.size} نتیجه"
                    if(found.isEmpty())results.addView(empty("نتیجه‌ای پیدا نشد","عبارت یا کد تعرفه را بررسی کنید."))
                    else found.forEach{tariffCard(results,it)}
                }
                pending=task
                mainHandler.postDelayed(task,180)
            }
            override fun afterTextChanged(s:Editable?){}
        })
    }
    private fun searchInput(hintText:String)=EditText(this).apply{
        hint=hintText;textSize=14f;setSingleLine(true);background=shape(Color.WHITE,14);setTextColor(ink);setHintTextColor(muted)
        typeface=Typeface.create("sans-serif",Typeface.NORMAL)
        textLocale=Locale("fa")
        textDirection=View.TEXT_DIRECTION_RTL
        layoutDirection=View.LAYOUT_DIRECTION_RTL
        textAlignment=View.TEXT_ALIGNMENT_VIEW_START
        gravity=Gravity.CENTER_VERTICAL or Gravity.RIGHT
        setPadding(dp(14),dp(13),dp(14),dp(13))
    }
    private fun expandableText(value:String,size:Float,color:Int,bold:Boolean=false,top:Int=0,bottom:Int=0):LinearLayout{
        val wrap=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(0,top,0,bottom)}
        val body=TextView(this).apply{
            text=value;textSize=size;setTextColor(color)
            if(bold)setTypeface(typeface,Typeface.BOLD)
            maxLines=3;ellipsize=android.text.TextUtils.TruncateAt.END
        }
        wrap.addView(body)
        if(value.length>105){
            val more=TextView(this).apply{
                text="بیشتر";textSize=11f;setTextColor(blue);setPadding(0,dp(3),0,0)
                setTypeface(typeface,Typeface.BOLD)
                setOnClickListener{
                    val expanded=body.maxLines==3
                    body.maxLines=if(expanded)Int.MAX_VALUE else 3
                    body.ellipsize=if(expanded)null else android.text.TextUtils.TruncateAt.END
                    text=if(expanded)"کمتر" else "بیشتر"
                }
            }
            wrap.addView(more)
        }
        return wrap
    }
    private fun tariffCard(parent:LinearLayout,t:Tariff){
        val box=card()
        val top=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        top.addView(text("کد ${t.code}",13f,blue,true),LinearLayout.LayoutParams(0,-2,1f))
        top.addView(TextView(this).apply{text=if(favorites.contains(t.code))"★" else "☆";textSize=23f;setTextColor(Color.rgb(222,164,54));setOnClickListener{if(!favorites.add(t.code))favorites.remove(t.code);save();text=if(favorites.contains(t.code))"★" else "☆"}})
        box.addView(top);box.addView(text(t.title,14f,navy,true).apply{setPadding(0,dp(9),0,dp(6))})
        box.addView(text("جزء حرفه‌ای: ${fmt(t.professional)}  •  جزء فنی: ${fmt(t.technical)}",10.5f,muted))
        box.setOnClickListener{detail(t)};parent.addView(box,lp(b=9))
    }
    private fun detail(t:Tariff){
        content.removeAllViews();section("جزئیات تعرفه","مبنای محاسبه: تعرفه‌های مرجع سال ۱۴۰۵")
        val box=card()
        box.addView(text("کد تعرفه  ${t.code}${if(t.feature.isNotBlank()) "  ${t.feature}" else ""}",14f,blue,true))
        box.addView(text(t.title,17f,navy,true).apply{setPadding(0,dp(10),0,dp(8))})
        if(t.description.isNotBlank())box.addView(text(t.description,12f,muted).apply{setPadding(0,0,0,dp(10))})
        val additiveNote=when(t.code){
            "978005" -> "کد الحاقی (+): برای محاسبه ویزیت پزشک عمومی با سابقه بیش از ۱۵ سال، همراه کد اصلی 970000 ثبت شود."
            "978000" -> "کد الحاقی (+): برای بیمار زیر ۱۲ سال، همراه کد ویزیت متخصص کودکان (970015)، فوق‌تخصص (970030) یا فلوشیپ (970035) ثبت شود."
            else -> ""
        }
        if(additiveNote.isNotEmpty()){
            val note=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=shape(Color.rgb(232,243,250),12);setPadding(dp(11),dp(10),dp(11),dp(10))}
            note.addView(text("نحوه ثبت کد الحاقی",11.5f,blue,true))
            note.addView(text(additiveNote,11.5f,ink).apply{setPadding(0,dp(4),0,0)})
            box.addView(note,lp(b=10))
        }
        listOf("ارزش کل نسبی" to fmt(t.total),"جزء حرفه‌ای" to fmt(t.professional),"جزء فنی" to fmt(t.technical),"ضریب بیهوشی" to fmt(t.anesthesia)).forEach{pair->valueRow(box,pair.first,pair.second)}
        content.addView(box,lp(b=12))
        val rates=card();rates.addView(text("مبالغ به تفکیک نوع مرکز (ریال)",14f,navy,true))
        facilityNames.forEachIndexed{idx,name->
            rates.addView(text(name,12f,blue,true).apply{setPadding(0,dp(10),0,dp(3))})
            valueRow(rates,"تعرفه",fmt(t.rate(idx)))
            valueRow(rates,if(idx==3)"سهم بیمه پایه" else "مبلغ تکمیلی",fmt(if(idx==3)t.governmentBaseShare() else t.supplementary(idx)))
        }
        valueRow(rates,"فرانشیز دولتی",fmt(t.governmentCopay()))
        content.addView(rates,lp(b=12))
        content.addView(button("افزودن به محاسبه",true){addToBasket(t);calculator()})
        content.addView(button("بازگشت به جستجو",false){search()}.apply{layoutParams=lp(b=8)})
    }
    private fun valueRow(parent:LinearLayout,label:String,value:String){
        val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
        row.addView(text(label,12f,muted),LinearLayout.LayoutParams(0,-2,1f))
        row.addView(text(value,13f,navy,true));parent.addView(row,lp(b=6))
    }
    private fun saved(){
        current="fav";nav();content.removeAllViews();section("علاقه‌مندی‌های من","کدهای ذخیره‌شده برای دسترسی سریع")
        val list=data.filter{favorites.contains(it.code)}
        if(list.isEmpty())content.addView(empty("هنوز تعرفه‌ای ذخیره نشده","در صفحه جستجو، ستاره کنار هر تعرفه را انتخاب کنید."))
        else list.forEach{tariffCard(content,it)}
    }
    private fun addToBasket(t:Tariff){
        val old=basket[t.code]
        if(old==null)basket[t.code]=BasketLine(t,1) else old.quantity++
        when(t.code){
            "978005" -> if(!basket.containsKey("970000"))
                Toast.makeText(this,"کد 978005 الحاقی است؛ آن را همراه ویزیت پزشک عمومی (970000) ثبت کنید.",Toast.LENGTH_LONG).show()
            "978000" -> if(!basket.keys.any{it in setOf("970015","970030","970035")})
                Toast.makeText(this,"کد 978000 الحاقی است؛ آن را همراه کد ویزیت متخصص، فوق‌تخصص یا فلوشیپ کودکان ثبت کنید.",Toast.LENGTH_LONG).show()
        }
    }
    private fun basketWarnings():List<String>{
        val warnings=mutableListOf<String>()
        val gpAddon=basket["978005"]
        val gpVisit=basket["970000"]
        if(gpAddon!=null && gpVisit==null)
            warnings.add("کد 978005 برای سابقه بالای ۱۵ سال، باید همراه کد ویزیت پزشک عمومی 970000 باشد.")
        else if(gpAddon!=null && gpVisit!=null && gpAddon.quantity!=gpVisit.quantity)
            warnings.add("تعداد کد الحاقی 978005 باید با تعداد ویزیت پزشک عمومی 970000 برابر باشد.")
        val childAddon=basket["978000"]
        val childVisits=listOf("970015","970030","970035").mapNotNull{basket[it]}
        if(childAddon!=null && childVisits.isEmpty())
            warnings.add("کد 978000 برای بیمار زیر ۱۲ سال، باید همراه کد ویزیت متخصص 970015، فوق‌تخصص 970030 یا فلوشیپ 970035 کودکان باشد.")
        else if(childAddon!=null && childVisits.size>1)
            warnings.add("برای کد 978000 فقط یک کد پایه ویزیت کودکان را انتخاب کنید.")
        else if(childAddon!=null && childVisits.single().quantity!=childAddon.quantity)
            warnings.add("تعداد کد الحاقی 978000 باید با تعداد ویزیت پایه کودکان برابر باشد.")
        return warnings
    }
    private fun calculator(){
        current="calc";nav();content.removeAllViews();section("محاسبه تعرفه خدمات","انتخاب نوع مرکز و افزودن یک یا چند خدمت")
        content.addView(text("نوع مرکز درمانی",12f,muted,true).apply{setPadding(0,0,0,dp(5))})
        val spinner=Spinner(this).apply{
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,facilityNames)
            setSelection(facility)
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
                override fun onNothingSelected(parent:AdapterView<*>?){}
                override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){facility=position;renderBasket()}
            }
        }
        content.addView(spinner,lp(b=14))
        content.addView(text("افزودن خدمت",14f,navy,true).apply{setPadding(0,0,0,dp(6))})
        val input=searchInput("کد یا نام خدمت را جستجو کنید");content.addView(input,lp(b=8))
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};content.addView(results,lp(b=14))
        var pending:Runnable?=null
        input.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,countChanged:Int){
                val q=s?.toString()?.trim().orEmpty()
                pending?.let{mainHandler.removeCallbacks(it)}
                results.removeAllViews()
                if(q.isBlank())return
                val task=Runnable {
                    val found=data.asSequence().filter{matches(it,q)}.take(20).toList()
                    if(found.isEmpty())results.addView(empty("خدمتی پیدا نشد","کد یا عبارت دیگری را امتحان کنید."))
                    else found.forEach{t->
                        val row=card()
                        row.addView(text("کد ${t.code}${if(t.feature.contains('+') || t.feature.contains('#')) "  ${t.feature}" else ""}",11f,blue,true))
                        row.addView(expandableText(t.title,12.5f,navy,true,dp(5),dp(7)))
                        row.addView(text("تعرفه ${facilityNames[facility]}: ${fmt(t.rate(facility))} ریال",11f,muted))
                        row.addView(button("افزودن به فهرست",true){addToBasket(t);renderBasket();input.text.clear()})
                        results.addView(row,lp(b=8))
                    }
                }
                pending=task
                mainHandler.postDelayed(task,180)
            }
            override fun afterTextChanged(s:Editable?){}
        })
        section("فهرست خدمات انتخاب‌شده")
        val basketView=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};content.addView(basketView)
        basketContainer=basketView
        renderBasket()
    }
    private var basketContainer:LinearLayout?=null
    private fun renderBasket(){
        val parent=basketContainer?:return
        parent.removeAllViews()
        if(basket.isEmpty()){parent.addView(empty("هنوز خدمتی انتخاب نشده","از بخش جستجو، خدمات موردنظر را اضافه کنید."));return}
        var total=0L;var base=0L;var supplement=0L
        basket.values.forEach{line->
            val t=line.tariff;val q=line.quantity
            val tariff=t.rate(facility)*q;val baseLine=(if(facility==3)t.governmentBaseShare() else t.baseShare())*q
            val sup=if(facility==3)0L else t.supplementary(facility)*q
            total+=tariff;base+=baseLine;supplement+=sup
            val box=card()
            box.addView(text("کد ${t.code}${if(t.feature.contains('+') || t.feature.contains('#')) "  ${t.feature}" else ""}",11f,blue,true))
            box.addView(expandableText(t.title,13f,navy,true,dp(5),dp(5)))
            box.addView(text("تعرفه واحد: ${fmt(t.rate(facility))} ریال",11f,muted))
            val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            controls.addView(button("−",false){if(line.quantity>1)line.quantity-- else basket.remove(t.code);renderBasket()},lp(dp(48),dp(42)))
            controls.addView(text("تعداد: ${q}",13f,navy,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,dp(42),1f))
            controls.addView(button("+",false){line.quantity++;renderBasket()},lp(dp(48),dp(42)))
            box.addView(controls,lp(b=6))
            box.addView(text("جمع این ردیف: ${fmt(tariff)} ریال",12f,blue,true))
            parent.addView(box,lp(b=8))
        }
        val summary=card()
        summary.addView(text("خلاصه محاسبه",15f,navy,true))
        valueRow(summary,"نوع مرکز",facilityNames[facility])
        valueRow(summary,"جمع تعرفه خدمات",fmt(total)+" ریال")
        valueRow(summary,if(facility==3)"سهم بیمه پایه" else "سهم پایه محاسبات تکمیلی",fmt(base)+" ریال")
        if(facility==3)valueRow(summary,"فرانشیز بیمار طبق کد",fmt(basket.values.sumOf{it.tariff.governmentCopay()*it.quantity})+" ریال")
        else valueRow(summary,"جمع مبلغ تکمیلی",fmt(supplement)+" ریال")
        parent.addView(summary,lp(b=10))
        basketWarnings().forEach{warning->
            val notice=card().apply{
                background=shape(Color.rgb(255,247,230),14)
                addView(text("نیازمند تکمیل کد الحاقی",12f,Color.rgb(145,91,12),true))
                addView(text(warning,12f,Color.rgb(110,76,25)).apply{setPadding(0,dp(5),0,0)})
            }
            parent.addView(notice,lp(b=8))
        }
        parent.addView(button("پاک کردن فهرست",false){basket.clear();renderBasket()})
    }

    private fun physioCalculator(){
        current="calc";nav();content.removeAllViews()
        section("محاسبه‌گر فیزیوتراپی","خدمت روتین به‌صورت پیش‌فرض؛ خدمات جانبی به انتخاب کاربر")
        val note=card()
        note.addView(text("مبنای محاسبه: خدمات سرپایی و پاراکلینیکی",12f,blue,true))
        note.addView(text("محاسبات سهم بیمه پایه و فرانشیز در این نرم‌افزار بر اساس ضوابط خدمات سرپایی و پاراکلینیکی انجام می‌شود. این محاسبات برای خدمات بستری قابل استفاده نیست و ضوابط اختصاصی بستری را پوشش نمی‌دهد.",11f,muted).apply{setPadding(0,dp(5),0,0)})
        content.addView(note,lp(b=12))
        content.addView(text("نوع مرکز درمانی",12f,muted,true).apply{setPadding(0,0,0,dp(5))})
        val spinner=Spinner(this).apply{
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,facilityNames)
            setSelection(facility)
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
                override fun onNothingSelected(parent:AdapterView<*>?){}
                override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){
                    facility=position;renderPhysioBasket()
                }
            }
        }
        content.addView(spinner,lp(b=12))
        val routine=data.firstOrNull{it.code=="901645"}
        if(routine!=null && !physioBasket.containsKey("901645"))physioBasket["901645"]=BasketLine(routine,1)
        section("فیزیوتراپی روتین","کد 901645؛ تعداد واحدها = تعداد اندام × تعداد جلسات")
        val countCard=card()
        val limbs=EditText(this).apply{
            hint="تعداد اندام / ناحیه";setSingleLine(true);inputType=android.text.InputType.TYPE_CLASS_NUMBER
            textSize=14f;gravity=Gravity.RIGHT;background=shape(Color.rgb(245,248,252),10);setPadding(dp(12),dp(10),dp(12),dp(10))
            textDirection=View.TEXT_DIRECTION_LTR;textAlignment=View.TEXT_ALIGNMENT_VIEW_END
        }
        val sessions=EditText(this).apply{
            hint="تعداد جلسات";setSingleLine(true);inputType=android.text.InputType.TYPE_CLASS_NUMBER
            textSize=14f;gravity=Gravity.RIGHT;setText("1");background=shape(Color.rgb(245,248,252),10);setPadding(dp(12),dp(10),dp(12),dp(10))
            textDirection=View.TEXT_DIRECTION_LTR;textAlignment=View.TEXT_ALIGNMENT_VIEW_END
        }
        countCard.addView(text("تعداد اندام یا ناحیه",11f,muted,true));countCard.addView(limbs,lp(b=8))
        countCard.addView(text("تعداد جلسات",11f,muted,true));countCard.addView(sessions,lp(b=10))
        countCard.addView(button("اعمال تعداد جلسات روتین",true){
            val limbCount=limbs.text.toString().toIntOrNull();val sessionCount=sessions.text.toString().toIntOrNull()
            if(limbCount==null||sessionCount==null||limbCount<1||sessionCount<1||limbCount>20||sessionCount>200){
                android.widget.Toast.makeText(this,"تعداد اندام و جلسات را بین ۱ تا ۲۰ و ۱ تا ۲۰۰ وارد کنید.",android.widget.Toast.LENGTH_SHORT).show()
            }else if(routine!=null){
                physioBasket["901645"]=BasketLine(routine,limbCount*sessionCount)
                renderPhysioBasket()
            }
        })
        content.addView(countCard,lp(b=12))
        section("فرانشیز قرارداد","درصد فرانشیز را نسبت به جمع کل تعرفه خدمات وارد کنید.")
        val franchiseCard=card()
        franchiseCard.addView(text("درصد فرانشیز (%)",11f,muted,true))
        val franchiseInput=EditText(this).apply{
            hint="مثلاً ۳۰";setSingleLine(true)
            inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            textSize=14f;gravity=Gravity.RIGHT
            background=shape(Color.rgb(245,248,252),10);setPadding(dp(12),dp(10),dp(12),dp(10))
            textDirection=View.TEXT_DIRECTION_LTR;textAlignment=View.TEXT_ALIGNMENT_VIEW_END
            setText(if(physioFranchisePercent==0.0) "" else physioFranchisePercent.toString())
        }
        franchiseInput.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){
                val p=s?.toString()?.replace("٫",".")?.toDoubleOrNull()?:0.0
                physioFranchisePercent=p.coerceIn(0.0,100.0)
                renderPhysioBasket()
            }
            override fun afterTextChanged(s:Editable?){}
        })
        franchiseCard.addView(franchiseInput,lp(b=5))
        franchiseCard.addView(text("فرانشیز ریالی به‌صورت خودکار محاسبه و با سهم بیمه پایه مقایسه می‌شود.",10.5f,muted))
        content.addView(franchiseCard,lp(b=12))
        section("خدمات انتخاب‌شده و نتیجه محاسبه","فهرست خدمات و مبلغ نهایی همین‌جا به‌روز می‌شود.")
        val basketView=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        content.addView(basketView,lp(b=14));physioContainer=basketView
        renderPhysioBasket()

        section("افزودن خدمات جانبی","برای لیزر و سایر خدمات، نام یا کد را جستجو کنید؛ تعداد را با + و − تغییر دهید.")
        val input=searchInput("مثلاً: لیزر، مگنت یا کد خدمت...")
        content.addView(input,lp(b=8))
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        content.addView(results,lp(b=12))
        val allowed=setOf("901620","901625","901645","901646","901660","901662","901665","901670","901680","901685","901690")
        fun render(q:String){
            results.removeAllViews()
            if(q.isBlank()){
                results.addView(text("خدمات جانبی فقط پس از جستجو نمایش داده می‌شوند تا فهرست طولانی و گیج‌کننده نباشد.",11.5f,muted).apply{setPadding(dp(4),dp(5),dp(4),dp(8))})
                return
            }
            val found=data.filter{it.code in allowed&&it.code!="901645"&&matches(it,q)}.take(20)
            if(found.isEmpty())results.addView(empty("خدمتی پیدا نشد","کد یا عبارت دیگری را جستجو کنید."))
            else found.forEach{t->
                val box=card()
                box.addView(text("کد "+t.code,11f,blue,true))
                box.addView(text(t.title,12.5f,navy,true).apply{setPadding(0,dp(5),0,dp(7))})
                box.addView(text("تعرفه هر واحد: "+fmt(t.rate(facility))+" ریال",11f,muted))
                val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
                val quantity=physioBasket[t.code]?.quantity?:0
                controls.addView(button("−",false){
                    val line=physioBasket[t.code]
                    if(line!=null){if(line.quantity>1)line.quantity-- else physioBasket.remove(t.code)}
                    renderPhysioBasket();render(q)
                },lp(dp(44),dp(40)))
                controls.addView(text(if(quantity==0)"افزودن به محاسبه" else "تعداد انتخاب‌شده: $quantity",12f,navy,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,dp(40),1f))
                controls.addView(button("+",true){
                    addServiceLine(physioBasket,t)
                    renderPhysioBasket();render(q)
                },lp(dp(44),dp(40)))
                box.addView(controls,lp(b=3))
                results.addView(box,lp(b=8))
            }
        }
        render("")
        var pending:Runnable?=null
        input.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){
                pending?.let{mainHandler.removeCallbacks(it)}
                val q=s?.toString()?.trim().orEmpty();val task=Runnable{render(q)}
                pending=task;mainHandler.postDelayed(task,160)
            }
            override fun afterTextChanged(s:Editable?){}
        })
    }
    private var physioContainer:LinearLayout?=null
    private var labContainer:LinearLayout?=null

    private fun renderPhysioBasket(){
        val parent=physioContainer?:return
        parent.removeAllViews()
        if(physioBasket.isEmpty()){
            parent.addView(empty("هنوز خدمتی انتخاب نشده","خدمت روتین یا خدمات جانبی را اضافه کنید."))
            return
        }
        var total=0L
        var base=0L
        physioBasket.values.forEach{line->
            val t=line.tariff
            val q=line.quantity
            val unit=t.rate(facility)
            val amount=unit*q
            total+=amount
            // Only routine physiotherapy (901645) and assessment/planning (901620)
            // are eligible for the basic-insurance share.
            if(t.code=="901645" || t.code=="901620"){
                val unitBase=if(t.code=="901645") 921200L else t.governmentBaseShare()
                base+=unitBase*q
            }
            val box=card()
            box.addView(text("کد ${t.code}",11f,blue,true))
            box.addView(expandableText(t.title,12.5f,navy,true,dp(5),dp(6)))
            box.addView(text("تعرفه واحد: ${fmt(unit)} ریال",10.5f,muted))
            val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            controls.addView(button("−",false){if(line.quantity>1)line.quantity-- else physioBasket.remove(t.code);renderPhysioBasket()},lp(dp(44),dp(40)))
            controls.addView(text("تعداد: $q",12f,navy,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,dp(40),1f))
            controls.addView(button("+",false){line.quantity++;renderPhysioBasket()},lp(dp(44),dp(40)))
            box.addView(controls,lp(b=6))
            box.addView(text("جمع ردیف: ${fmt(amount)} ریال",11.5f,blue,true))
            parent.addView(box,lp(b=8))
        }
        val franchise=(total*physioFranchisePercent/100.0).roundToLong()
        val deduction=maxOf(franchise,base)
        val summary=card()
        summary.addView(text("خلاصه محاسبه فیزیوتراپی",14f,navy,true))
        valueRow(summary,"نوع مرکز",facilityNames[facility])
        valueRow(summary,"جمع کل تعرفه خدمات",fmt(total)+" ریال")
        valueRow(summary,"سهم بیمه پایه (فقط خدمات مشمول)",fmt(base)+" ریال")
        valueRow(summary,"درصد فرانشیز قرارداد",fmt(physioFranchisePercent)+"٪")
        valueRow(summary,"فرانشیز محاسبه‌شده",fmt(franchise)+" ریال")
        valueRow(summary,"مبنای کسر؛ عدد بزرگ‌تر",fmt(deduction)+" ریال")
        valueRow(summary,"قابل پرداخت",fmt((total-deduction).coerceAtLeast(0L))+" ریال")
        parent.addView(summary,lp(b=10))
        parent.addView(button("پاک کردن فهرست",false){physioBasket.clear();renderPhysioBasket()})
    }

    private val labAliasMap=mapOf(
                // Hematology and routine panels
                "cbc" to listOf("802000"), "hemogram" to listOf("802000"), "bloodcount" to listOf("802000"), "completebloodcount" to listOf("802000"), "شمارشکاملخون" to listOf("802000"), "cbcdiff" to listOf("802000"),
                "آزمایشکاملخون" to listOf("802000"), "شمارشسلولهایخون" to listOf("802000"), "سلولهایخون" to listOf("802000"), "هموگرام" to listOf("802000"), "سیبیسی" to listOf("802000"),
                "fbs" to listOf("800400"), "fastingbloodsugar" to listOf("800400"), "fastingglucose" to listOf("800400"), "glucose" to listOf("800400"), "bs" to listOf("800400"), "قندخون" to listOf("800400"), "قندناشتا" to listOf("800400"), "قندخونناشتا" to listOf("800400"), "گلوکزناشتا" to listOf("800400"),
                "esr" to listOf("802030"), "sedrate" to listOf("802030"), "سدیمانتاسیون" to listOf("802030"),
                "retic" to listOf("802020"), "reticulocyte" to listOf("802020"), "reticulocytes" to listOf("802020"), "رتیکولوسیت" to listOf("802020"),
                "platelet" to listOf("802025"), "plt" to listOf("802025"), "پلاکت" to listOf("802025"),
                "2hpp" to listOf("800405"), "pp2" to listOf("800405"), "gtt" to listOf("800410"), "ogtt" to listOf("800410"),
                "bun" to listOf("800415"), "urea" to listOf("800415"), "اوره" to listOf("800415"),
                "creatinine" to listOf("800420"), "creat" to listOf("800420"),  "کراتینین" to listOf("800420"),
                "uricacid" to listOf("800425"),  "اسیداوریک" to listOf("800425"),
                // Lipid profile
                "tg" to listOf("800430"), "triglyceride" to listOf("800430"), "triglycerides" to listOf("800430"),
                "chol" to listOf("800435"), "cholesterol" to listOf("800435"), "tc" to listOf("800435"),
                "hdl" to listOf("800440"), "hdlcholesterol" to listOf("800440"), "ldl" to listOf("800445"), "ldlcholesterol" to listOf("800445"),
                // Electrolytes and minerals: serum and urine are kept as separate selectable codes
                "na" to listOf("800460","800461"), "sodium" to listOf("800460","800461"), "serumsodium" to listOf("800460"), "urinesodium" to listOf("800461"), "سدیم" to listOf("800460","800461"),
                "k" to listOf("800465","800466"), "potassium" to listOf("800465","800466"), "serumpotassium" to listOf("800465"), "urinepotassium" to listOf("800466"), "پتاسیم" to listOf("800465","800466"),
                "cl" to listOf("800470","800471"), "chloride" to listOf("800470","800471"), "serumchloride" to listOf("800470"), "urinechloride" to listOf("800471"), "کلر" to listOf("800470","800471"),
                "co2" to listOf("800475"), "hco3" to listOf("800475"), "bicarbonate" to listOf("800475"),
                "ca" to listOf("800485","800486"), "calcium" to listOf("800485","800486"), "serumcalcium" to listOf("800485"), "urinecalcium" to listOf("800486"), "کلسیم" to listOf("800485","800486"),
                "phosphorus" to listOf("800495","800496"), "phos" to listOf("800495","800496"), "phosphate" to listOf("800495","800496"), "serumphosphorus" to listOf("800495"), "urinephosphorus" to listOf("800496"),
                "mg" to listOf("800810","800815"), "magnesium" to listOf("800810","800815"), "serummagnesium" to listOf("800810"), "ionizedmagnesium" to listOf("800815"), "منیزیم" to listOf("800810","800815"), "منیزیمسرم" to listOf("800810"), "منیزیمیونیزه" to listOf("800815"),
                "iron" to listOf("800500"), "fe" to listOf("800500"), "tibc" to listOf("800505"),
                "albumin" to listOf("800515"), "totalprotein" to listOf("800520"), "protein" to listOf("800510","800520"), "tprot" to listOf("800520"),
                "ldh" to listOf("800555","800556"), "serumldh" to listOf("800555"), "ldhserum" to listOf("800555"), "bodyfluidldh" to listOf("800556"), "ldhbodyfluid" to listOf("800556"), "ck" to listOf("800565"), "cpk" to listOf("800565"), "ckmb" to listOf("800570","800571"), "cpkmb" to listOf("800570","800571"),
                "alp" to listOf("800540"), "alkalinephosphatase" to listOf("800540"),
                "ast" to listOf("800530"), "sgot" to listOf("800530"), "alt" to listOf("800535"), "sgpt" to listOf("800535"), "ggt" to listOf("800605"),
                "amylase" to listOf("800585","800586"), "serumamylase" to listOf("800585"), "urineamylase" to listOf("800586"), "amylaseurine" to listOf("800586"), "lipase" to listOf("800590"),
                "hba1c" to listOf("800800"), "ferritin" to listOf("801170"), "فریتین" to listOf("801170"), "troponin" to listOf("801040","801045"), "tni" to listOf("801040","801045"), "tnt" to listOf("801040","801045"), "a1c" to listOf("800800"), "glycatedhemoglobin" to listOf("800800"),
                // Thyroid and reproductive hormones: method-specific codes remain separate
                "t3" to listOf("801400","801401"), "t4" to listOf("801405","801407"), "t3uptake" to listOf("801410","801411"),
                "ft3" to listOf("801420","801421"), "freet3" to listOf("801420","801421"), "ft4" to listOf("801425","801427"), "freet4" to listOf("801425","801427"),
                "tsh" to listOf("801415","801417"), "trh" to listOf("801430"),
                "fsh" to listOf("801440","801441"), "lh" to listOf("801445","801446","801447"), "lhserum" to listOf("801445","801447"), "lhurine" to listOf("801446"),
                "prolactin" to listOf("801450","801451"), "پرولاکتین" to listOf("801450","801451"),
                "testosterone" to listOf("801455"), "freetestosterone" to listOf("801460"),
                "dheas" to listOf("801465"), "dhea" to listOf("801470"), "progesterone" to listOf("801475"), "17ohprogesterone" to listOf("801480"),
                "estradiol" to listOf("801485"), "e2" to listOf("801485","801456"), "e2serum" to listOf("801485"), "e2urine" to listOf("801456"), "estradiolserum" to listOf("801485"), "estradiolurine" to listOf("801456"),
                "vitamind" to listOf("801510"), "25ohd" to listOf("801510"), "25hydroxyvitamind" to listOf("801510"),
                "b12" to listOf("801130"), "vitaminb12" to listOf("801130"), "vitaminc" to listOf("801110"),
                "cortisol" to listOf("801550","801551"), "serumcortisol" to listOf("801550"), "urinecortisol" to listOf("801551"), "cortisolurine" to listOf("801551"), "acth" to listOf("801545"), "hgh" to listOf("801555"),
                "amh" to listOf("803510"), "psa" to listOf("801820","801825"), "freepsa" to listOf("801825"),
                "betahcg" to listOf("801590","801591","801595"), "freebetahcg" to listOf("801620"), "hcgurine" to listOf("802870"),
                // Coagulation, inflammation and immunology
                "ddimer" to listOf("802330"), "d-dimer" to listOf("802330"), "دیمر" to listOf("802330"),
                "pt" to listOf("802215"), "inr" to listOf("802215"), "ptinr" to listOf("802215"), "ptt" to listOf("802220"), "aptt" to listOf("802220"),
                "crp" to listOf("802800","802805"), "hscrp" to listOf("803325"), "ana" to listOf("802880","802881"),
                "antidsdna" to listOf("803505"), "dsdna" to listOf("803505"),
                // Infectious disease; qualitative antibody and PCR are not conflated
                "hbsag" to listOf("803205"), "hepatitisbsurfaceantigen" to listOf("803205"), "antihbs" to listOf("803220"), "hbsab" to listOf("803220"),
                "hbvpcr" to listOf("805084","805094"), "hbvviralload" to listOf("805084"), "hbvqualitativepcr" to listOf("805094"),
                "hivpcr" to listOf("805100"), "hivviralload" to listOf("805081"), "hivp24antigen" to listOf("803190"), "hivp24" to listOf("803190"), "hivp24ag" to listOf("803190"), "p24" to listOf("803190"), "hivcombo" to listOf("803185"), "hiv1and2antigenantibody" to listOf("803185"),
                "hcv" to listOf("803255","805102","805082"), "hcvab" to listOf("803255"), "hcvpcr" to listOf("805102"), "hcvviralload" to listOf("805082"),
                "hiv" to listOf("803186","803185","803190"), "hivab" to listOf("803186"), "hivantibody" to listOf("803186"), "hivantigenantibody" to listOf("803185"),
                // Urine and stool
                "urine" to listOf("800200"), "urinalysis" to listOf("800200"), "uaurine" to listOf("800200"), "آزمایشادرار" to listOf("800200"), "آزمایشکاملادرار" to listOf("800200"), "آنالیزادرار" to listOf("800200"), "تجزیهادرار" to listOf("800200"), "ادرارکامل" to listOf("800200"),
                "urineculture" to listOf("804000"), "uc" to listOf("804000"), "کشتادرار" to listOf("804000"), "کشتادرارواستریپ" to listOf("804000"), "bloodculture" to listOf("804010"), "کشتخون" to listOf("804010"), "throatculture" to listOf("804015"), "کشتحلق" to listOf("804015"), "woundculture" to listOf("804035","804183"), "کشتزخم" to listOf("804035","804183"), "vaginalculture" to listOf("804040"), "کشتواژن" to listOf("804040"), "fungalculture" to listOf("804095"), "کشتقارچ" to listOf("804095"), "fungalsmear" to listOf("804090"), "tbsmear" to listOf("804075"), "tbculture" to listOf("804080"), "ubt" to listOf("804165"), "تستتنفسیهلیکوباکتر" to listOf("804165"),
                "stoolculture" to listOf("804005"), "fecalculture" to listOf("804005"), "stoolova" to listOf("804100"), "ovaandparasites" to listOf("804100"),
                "fit" to listOf("804105"), "occultblood" to listOf("804105"), "hpyloriantigen" to listOf("803560")
                "bilirubin" to listOf("800525"), "totalbilirubin" to listOf("800525"), "directbilirubin" to listOf("800525"), "بیلیروبین" to listOf("800525"),
                "g6pd" to listOf("800580"), "favismtest" to listOf("800580"), "کمبودg6pd" to listOf("800580"),
                "folate" to listOf("801125"), "folicacid" to listOf("801125"), "اسیدفولیک" to listOf("801125"), "فولات" to listOf("801125"),
                "ammonia" to listOf("801010"), "آمونیاک" to listOf("801010"),
                "myoglobin" to listOf("801025","801026"), "serummyoglobin" to listOf("801025"), "urinemoglobin" to listOf("801026"),
                "homocysteine" to listOf("801050","801051"), "serumhomocysteine" to listOf("801050"), "urinehomocysteine" to listOf("801051"),
                "pth" to listOf("801500"), "parathyroidhormone" to listOf("801500"), "هورمونپاراتیروئید" to listOf("801500"),
                "lpa" to listOf("801205"), "lipoproteina" to listOf("801205"),
                "ntprobnp" to listOf("803660"), "ntprobnP" to listOf("803660"),
                "bloodgas" to listOf("801080","801082"), "abg" to listOf("801080","801082"), "گازخون" to listOf("801080","801082"),
                "urineurea" to listOf("800416"), "urinecreatinine" to listOf("800421"), "urineuricacid" to listOf("800426"),
                "ionizedcalcium" to listOf("800490"), "کلسیم‌یونیزه" to listOf("800490"),
                "transferrin" to listOf("801145"), "transferrinsaturation" to listOf("801150"),
                "hpyloristoolantigen" to listOf("803560"), "hpiloriantigen" to listOf("803560"),
                "cdifficileantigen" to listOf("803635"), "clostridiumdifficile" to listOf("803635"),
                "covidrapid" to listOf("805120"), "covid19rapid" to listOf("805120"), "کرونارپید" to listOf("805120"),
                "hemoglobinelectrophoresis" to listOf("800705","800710"), "الکتروفورزهموگلوبین" to listOf("800705","800710"),
            )
    private fun labCalculator(){
        current="calc";nav();content.removeAllViews()
        section("محاسبه‌گر آزمایشگاه","ورود چند کد یا اختصار و محاسبه یکجای تعرفه‌ها")
        val note=card()
        note.addView(text("جستجوی کد و اختصار",12f,blue,true))
        note.addView(text("CBC، AMH و نام یا کد سایر آزمایش‌ها را وارد کنید. در موارد چندکدی، گزینه‌ها جداگانه نمایش داده می‌شوند تا خودتان انتخاب کنید.",11f,muted).apply{setPadding(0,dp(5),0,0)})
        content.addView(note,lp(b=12))
        content.addView(text("نوع مرکز درمانی",12f,muted,true).apply{setPadding(0,0,0,dp(5))})
        val spinner=Spinner(this).apply{
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,facilityNames)
            setSelection(facility)
            onItemSelectedListener=object:AdapterView.OnItemSelectedListener{
                override fun onNothingSelected(parent:AdapterView<*>?){}
                override fun onItemSelected(parent:AdapterView<*>?,view:View?,position:Int,id:Long){facility=position;renderServiceBasket(labBasket,labContainer,"آزمایشگاه")}
            }
        }
        content.addView(spinner,lp(b=12))
        section("ورود کد یا اختصار آزمایش")
        val input=searchInput("مثلاً CBC، AMH، Na یا Anti-dsDNA")
        content.addView(input,lp(b=8))
        val results=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        content.addView(results,lp(b=12))
        fun labCandidates(raw:String):List<Tariff>{
            val q=normalizeSearch(raw).replace(" ","")

                // Hematology and routine panels
                "cbc" to listOf("802000"), "hemogram" to listOf("802000"), "bloodcount" to listOf("802000"), "completebloodcount" to listOf("802000"), "شمارشکاملخون" to listOf("802000"), "cbcdiff" to listOf("802000"),
                "آزمایشکاملخون" to listOf("802000"), "شمارشسلولهایخون" to listOf("802000"), "سلولهایخون" to listOf("802000"), "هموگرام" to listOf("802000"), "سیبیسی" to listOf("802000"),
                "fbs" to listOf("800400"), "fastingbloodsugar" to listOf("800400"), "fastingglucose" to listOf("800400"), "glucose" to listOf("800400"), "bs" to listOf("800400"), "قندخون" to listOf("800400"), "قندناشتا" to listOf("800400"), "قندخونناشتا" to listOf("800400"), "گلوکزناشتا" to listOf("800400"),
                "esr" to listOf("802030"), "sedrate" to listOf("802030"), "سدیمانتاسیون" to listOf("802030"),
                "retic" to listOf("802020"), "reticulocyte" to listOf("802020"), "reticulocytes" to listOf("802020"), "رتیکولوسیت" to listOf("802020"),
                "platelet" to listOf("802025"), "plt" to listOf("802025"), "پلاکت" to listOf("802025"),
                "2hpp" to listOf("800405"), "pp2" to listOf("800405"), "gtt" to listOf("800410"), "ogtt" to listOf("800410"),
                "bun" to listOf("800415"), "urea" to listOf("800415"), "اوره" to listOf("800415"),
                "creatinine" to listOf("800420"), "creat" to listOf("800420"),  "کراتینین" to listOf("800420"),
                "uricacid" to listOf("800425"),  "اسیداوریک" to listOf("800425"),
                // Lipid profile
                "tg" to listOf("800430"), "triglyceride" to listOf("800430"), "triglycerides" to listOf("800430"),
                "chol" to listOf("800435"), "cholesterol" to listOf("800435"), "tc" to listOf("800435"),
                "hdl" to listOf("800440"), "hdlcholesterol" to listOf("800440"), "ldl" to listOf("800445"), "ldlcholesterol" to listOf("800445"),
                // Electrolytes and minerals: serum and urine are kept as separate selectable codes
                "na" to listOf("800460","800461"), "sodium" to listOf("800460","800461"), "serumsodium" to listOf("800460"), "urinesodium" to listOf("800461"), "سدیم" to listOf("800460","800461"),
                "k" to listOf("800465","800466"), "potassium" to listOf("800465","800466"), "serumpotassium" to listOf("800465"), "urinepotassium" to listOf("800466"), "پتاسیم" to listOf("800465","800466"),
                "cl" to listOf("800470","800471"), "chloride" to listOf("800470","800471"), "serumchloride" to listOf("800470"), "urinechloride" to listOf("800471"), "کلر" to listOf("800470","800471"),
                "co2" to listOf("800475"), "hco3" to listOf("800475"), "bicarbonate" to listOf("800475"),
                "ca" to listOf("800485","800486"), "calcium" to listOf("800485","800486"), "serumcalcium" to listOf("800485"), "urinecalcium" to listOf("800486"), "کلسیم" to listOf("800485","800486"),
                "phosphorus" to listOf("800495","800496"), "phos" to listOf("800495","800496"), "phosphate" to listOf("800495","800496"), "serumphosphorus" to listOf("800495"), "urinephosphorus" to listOf("800496"),
                "mg" to listOf("800810","800815"), "magnesium" to listOf("800810","800815"), "serummagnesium" to listOf("800810"), "ionizedmagnesium" to listOf("800815"), "منیزیم" to listOf("800810","800815"), "منیزیمسرم" to listOf("800810"), "منیزیمیونیزه" to listOf("800815"),
                "iron" to listOf("800500"), "fe" to listOf("800500"), "tibc" to listOf("800505"),
                "albumin" to listOf("800515"), "totalprotein" to listOf("800520"), "protein" to listOf("800510","800520"), "tprot" to listOf("800520"),
                "ldh" to listOf("800555","800556"), "serumldh" to listOf("800555"), "ldhserum" to listOf("800555"), "bodyfluidldh" to listOf("800556"), "ldhbodyfluid" to listOf("800556"), "ck" to listOf("800565"), "cpk" to listOf("800565"), "ckmb" to listOf("800570","800571"), "cpkmb" to listOf("800570","800571"),
                "alp" to listOf("800540"), "alkalinephosphatase" to listOf("800540"),
                "ast" to listOf("800530"), "sgot" to listOf("800530"), "alt" to listOf("800535"), "sgpt" to listOf("800535"), "ggt" to listOf("800605"),
                "amylase" to listOf("800585","800586"), "serumamylase" to listOf("800585"), "urineamylase" to listOf("800586"), "amylaseurine" to listOf("800586"), "lipase" to listOf("800590"),
                "hba1c" to listOf("800800"), "ferritin" to listOf("801170"), "فریتین" to listOf("801170"), "troponin" to listOf("801040","801045"), "tni" to listOf("801040","801045"), "tnt" to listOf("801040","801045"), "a1c" to listOf("800800"), "glycatedhemoglobin" to listOf("800800"),
                // Thyroid and reproductive hormones: method-specific codes remain separate
                "t3" to listOf("801400","801401"), "t4" to listOf("801405","801407"), "t3uptake" to listOf("801410","801411"),
                "ft3" to listOf("801420","801421"), "freet3" to listOf("801420","801421"), "ft4" to listOf("801425","801427"), "freet4" to listOf("801425","801427"),
                "tsh" to listOf("801415","801417"), "trh" to listOf("801430"),
                "fsh" to listOf("801440","801441"), "lh" to listOf("801445","801446","801447"), "lhserum" to listOf("801445","801447"), "lhurine" to listOf("801446"),
                "prolactin" to listOf("801450","801451"), "پرولاکتین" to listOf("801450","801451"),
                "testosterone" to listOf("801455"), "freetestosterone" to listOf("801460"),
                "dheas" to listOf("801465"), "dhea" to listOf("801470"), "progesterone" to listOf("801475"), "17ohprogesterone" to listOf("801480"),
                "estradiol" to listOf("801485"), "e2" to listOf("801485","801456"), "e2serum" to listOf("801485"), "e2urine" to listOf("801456"), "estradiolserum" to listOf("801485"), "estradiolurine" to listOf("801456"),
                "vitamind" to listOf("801510"), "25ohd" to listOf("801510"), "25hydroxyvitamind" to listOf("801510"),
                "b12" to listOf("801130"), "vitaminb12" to listOf("801130"), "vitaminc" to listOf("801110"),
                "cortisol" to listOf("801550","801551"), "serumcortisol" to listOf("801550"), "urinecortisol" to listOf("801551"), "cortisolurine" to listOf("801551"), "acth" to listOf("801545"), "hgh" to listOf("801555"),
                "amh" to listOf("803510"), "psa" to listOf("801820","801825"), "freepsa" to listOf("801825"),
                "betahcg" to listOf("801590","801591","801595"), "freebetahcg" to listOf("801620"), "hcgurine" to listOf("802870"),
                // Coagulation, inflammation and immunology
                "ddimer" to listOf("802330"), "d-dimer" to listOf("802330"), "دیمر" to listOf("802330"),
                "pt" to listOf("802215"), "inr" to listOf("802215"), "ptinr" to listOf("802215"), "ptt" to listOf("802220"), "aptt" to listOf("802220"),
                "crp" to listOf("802800","802805"), "hscrp" to listOf("803325"), "ana" to listOf("802880","802881"),
                "antidsdna" to listOf("803505"), "dsdna" to listOf("803505"),
                // Infectious disease; qualitative antibody and PCR are not conflated
                "hbsag" to listOf("803205"), "hepatitisbsurfaceantigen" to listOf("803205"), "antihbs" to listOf("803220"), "hbsab" to listOf("803220"),
                "hbvpcr" to listOf("805084","805094"), "hbvviralload" to listOf("805084"), "hbvqualitativepcr" to listOf("805094"),
                "hivpcr" to listOf("805100"), "hivviralload" to listOf("805081"), "hivp24antigen" to listOf("803190"), "hivp24" to listOf("803190"), "hivp24ag" to listOf("803190"), "p24" to listOf("803190"), "hivcombo" to listOf("803185"), "hiv1and2antigenantibody" to listOf("803185"),
                "hcv" to listOf("803255","805102","805082"), "hcvab" to listOf("803255"), "hcvpcr" to listOf("805102"), "hcvviralload" to listOf("805082"),
                "hiv" to listOf("803186","803185","803190"), "hivab" to listOf("803186"), "hivantibody" to listOf("803186"), "hivantigenantibody" to listOf("803185"),
                // Urine and stool
                "urine" to listOf("800200"), "urinalysis" to listOf("800200"), "uaurine" to listOf("800200"), "آزمایشادرار" to listOf("800200"), "آزمایشکاملادرار" to listOf("800200"), "آنالیزادرار" to listOf("800200"), "تجزیهادرار" to listOf("800200"), "ادرارکامل" to listOf("800200"),
                "urineculture" to listOf("804000"), "uc" to listOf("804000"), "کشتادرار" to listOf("804000"), "کشتادرارواستریپ" to listOf("804000"), "bloodculture" to listOf("804010"), "کشتخون" to listOf("804010"), "throatculture" to listOf("804015"), "کشتحلق" to listOf("804015"), "woundculture" to listOf("804035","804183"), "کشتزخم" to listOf("804035","804183"), "vaginalculture" to listOf("804040"), "کشتواژن" to listOf("804040"), "fungalculture" to listOf("804095"), "کشتقارچ" to listOf("804095"), "fungalsmear" to listOf("804090"), "tbsmear" to listOf("804075"), "tbculture" to listOf("804080"), "ubt" to listOf("804165"), "تستتنفسیهلیکوباکتر" to listOf("804165"),
                "stoolculture" to listOf("804005"), "fecalculture" to listOf("804005"), "stoolova" to listOf("804100"), "ovaandparasites" to listOf("804100"),
                "fit" to listOf("804105"), "occultblood" to listOf("804105"), "hpyloriantigen" to listOf("803560")
            )
            val exactAliases=labAliasMap[q] ?: emptyList()
            if(exactAliases.isNotEmpty())return exactAliases.distinct().mapNotNull{c->data.firstOrNull{it.code==c}}
            // Match partial abbreviations and Persian clinical phrases as well as exact aliases.
            // Avoid one- and two-character Latin fragments such as "a", "k" or "na".
            val latinOnly=q.all { it in 'a'..'z' || it in '0'..'9' }
            val minLength=if(latinOnly) 3 else 2
            val aliasCodes=if(q.length>=minLength) labAliasMap.entries
                .filter { (alias,_) -> alias.length>=minLength && (alias.startsWith(q) || q.startsWith(alias)) }
                .sortedByDescending { it.key.length }
                .flatMap { it.value }.distinct() else emptyList()
            if(aliasCodes.isNotEmpty())return aliasCodes.mapNotNull{c->data.firstOrNull{it.code==c}}
            return data.asSequence().filter{it.code.startsWith("8") && matches(it,raw)}.take(30).toList()
        }
        fun render(q:String){
            results.removeAllViews()
            if(q.isBlank())return
            val found=labCandidates(q)
            if(found.isEmpty()){
                results.addView(empty("موردی پیدا نشد","اختصار یا کد را بررسی کنید؛ می‌توانید نام کامل آزمایش را هم وارد کنید."))
                return
            }
            found.forEach{t->
                val box=card()
                box.addView(text("کد ${t.code}",11f,blue,true))
                box.addView(text(t.title,12.5f,navy,true).apply{setPadding(0,dp(5),0,dp(7))})
                when(t.code){
                    "801082" -> box.addView(text("توجه: این کد مربوط به پنل گازهای خون همراه با سدیم است؛ کد مستقل سدیم نیست. پیش از افزودن، شرح قبض را کنترل کنید.",10.5f,Color.rgb(145,91,12)).apply{setPadding(0,0,0,dp(7))})
                    "802955","803505" -> box.addView(text(if(t.code=="802955")"گزینه کیفی/نیمه‌کمی" else "گزینه کمی",10.5f,muted).apply{setPadding(0,0,0,dp(7))})
                    "802880","802881" -> box.addView(text(if(t.code=="802880")"روش ایمونوفلورسانس" else "روش الایزا",10.5f,muted).apply{setPadding(0,0,0,dp(7))})
                }
                box.addView(text("تعرفه واحد: ${fmt(t.rate(facility))} ریال",11f,muted))
                box.addView(button("افزودن به فهرست محاسبه",true){
                    addServiceLine(labBasket,t)
                    input.setText("")
                    renderServiceBasket(labBasket,labContainer,"آزمایشگاه")
                })
                results.addView(box,lp(b=8))
            }
        }
        var pending:Runnable?=null
        input.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){
                pending?.let{mainHandler.removeCallbacks(it)}
                val q=s?.toString()?.trim().orEmpty()
                val task=Runnable{render(q)}
                pending=task;mainHandler.postDelayed(task,160)
            }
            override fun afterTextChanged(s:Editable?){}
        })
        section("آزمایش‌های انتخاب‌شده")
        val basketView=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        content.addView(basketView);labContainer=basketView
        renderServiceBasket(labBasket,labContainer,"آزمایشگاه")
    }
    private fun addServiceLine(target:LinkedHashMap<String,BasketLine>,t:Tariff){
        val old=target[t.code]
        if(old==null)target[t.code]=BasketLine(t,1) else old.quantity++
    }
    private fun renderServiceBasket(target:LinkedHashMap<String,BasketLine>,container:LinearLayout?,label:String){
        val parent=container?:return
        parent.removeAllViews()
        if(target.isEmpty()){
            parent.addView(empty("هنوز خدمتی انتخاب نشده","با جستجوی کد یا نام، خدمات موردنظر را اضافه کنید."))
            return
        }
        var total=0L;var base=0L;var supplement=0L
        target.values.forEach{line->
            val t=line.tariff;val q=line.quantity
            val amount=t.rate(facility)*q
            total+=amount
            base+=(if(facility==3)t.governmentBaseShare() else t.baseShare())*q
            if(facility!=3)supplement+=t.supplementary(facility)*q
            val box=card()
            box.addView(text("کد ${t.code}",11f,blue,true))
            box.addView(expandableText(t.title,12.5f,navy,true,dp(5),dp(6)))
            box.addView(text("تعرفه واحد: ${fmt(t.rate(facility))} ریال",10.5f,muted))
            val controls=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            controls.addView(button("−",false){if(line.quantity>1)line.quantity-- else target.remove(t.code);renderServiceBasket(target,parent,label)},lp(dp(44),dp(40)))
            controls.addView(text("تعداد: $q",12f,navy,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,dp(40),1f))
            controls.addView(button("+",false){line.quantity++;renderServiceBasket(target,parent,label)},lp(dp(44),dp(40)))
            box.addView(controls,lp(b=6))
            box.addView(text("جمع ردیف: ${fmt(amount)} ریال",11.5f,blue,true))
            parent.addView(box,lp(b=8))
        }
        val summary=card()
        summary.addView(text("خلاصه محاسبه",14f,navy,true))
        valueRow(summary,"نوع مرکز",facilityNames[facility])
        valueRow(summary,"جمع تعرفه $label",fmt(total)+" ریال")
        valueRow(summary,"سهم بیمه پایه",fmt(base)+" ریال")
        if(facility==3)valueRow(summary,"فرانشیز بیمار طبق کد",fmt(target.values.sumOf{it.tariff.governmentCopay()*it.quantity})+" ریال")
        else valueRow(summary,"مبلغ قابل محاسبه تکمیلی",fmt(supplement)+" ریال")
        parent.addView(summary,lp(b=10))
        parent.addView(button("پاک کردن فهرست",false){target.clear();renderServiceBasket(target,parent,label)})
    }

    private fun button(title:String,primary:Boolean,click:()->Unit):TextView=TextView(this).apply{
        text=title;textSize=13.5f
        if(primary){setTextColor(Color.WHITE);typeface=Typeface.DEFAULT_BOLD;background=shape(blue,12)}
        else{setTextColor(blue);background=shape(Color.rgb(232,243,250),12)}
        gravity=Gravity.CENTER;setPadding(dp(12),dp(11),dp(12),dp(11));setOnClickListener{click()}
    }
}
