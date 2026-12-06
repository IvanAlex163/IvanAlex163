package com.finmate.personal;

import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.text.*;
import java.util.*;
import java.util.regex.*;

public class MainActivity extends Activity {
    private static final int BG=Color.rgb(7,16,31), CARD=Color.rgb(20,31,50),
       CARD2=Color.rgb(27,42,64), WHITE=Color.WHITE, MUTED=Color.rgb(156,170,191),
       GREEN=Color.rgb(42,229,131), BLUE=Color.rgb(65,140,245), RED=Color.rgb(245,88,103);
    private static final int VOICE_REQUEST=41;
    private final String[] CATEGORIES={"Продукты","Автомобиль","Кафе и рестораны","Коммунальные","Связь и интернет","Транспорт","Здоровье","Одежда","Развлечения","Другое"};
    private final String[] TABS={"Главная","Расходы","Покупки","Статистика"};
    private final String[] TAB_SYMBOLS={"⌂","▤","🛒","▥"};
    private Db db;
    private LinearLayout root,body;
    private int activeTab=0, monthOffset=0, statsMode=0, statsOffset=0;
    private String currency="UZS", pendingRaw="", pendingType="shopping", voiceMode="shopping";
    private boolean resumed=false,voicePending=false;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private android.content.SharedPreferences prefs;
    private long resetId(){return prefs.getLong("stats_reset_after_id",0L);}

    private int dp(float n){return Math.round(getResources().getDisplayMetrics().density*n);}
    private TextView txt(String text,int sp,int color,boolean bold){
        TextView t=new TextView(this);
        t.setText(text);t.setTextSize(sp);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL);return t;
    }
    private LinearLayout col(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void pad(View v,int h,int z){v.setPadding(dp(h),dp(z),dp(h),dp(z));}
    private void gap(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private GradientDrawable bg(int color,int r){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));return g;}
    private GradientDrawable grad(int first,int last,int r){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{first,last});
        g.setCornerRadius(dp(r));return g;
    }
    private LinearLayout surface(int color,int radius,int hPad,int vPad){
        LinearLayout l=col();l.setBackground(bg(color,radius));pad(l,hPad,vPad);return l;
    }
    private void addCard(LinearLayout into,View view,int space){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(space);into.addView(view,p);
    }
    private void addWeighted(View v,LinearLayout l,float weight,int margin){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,weight);p.rightMargin=dp(margin);l.addView(v,p);
    }
    private TextView action(String label,int color,int textColor,Runnable click){
        TextView v=txt(label,15,textColor,true);v.setGravity(Gravity.CENTER);pad(v,14,16);
        v.setBackground(bg(color,16));v.setOnClickListener(x->click.run());return v;
    }
    private TextView gradientAction(String label,int a,int b,Runnable click){
        TextView v=action(label,a,WHITE,click);v.setBackground(grad(a,b,16));return v;
    }
    private EditText input(String hint){
        EditText e=new EditText(this);e.setTextColor(WHITE);e.setHintTextColor(MUTED);
        e.setTextSize(16);e.setHint(hint);e.setSingleLine(true);
        e.setBackground(bg(CARD2,13));pad(e,14,13);return e;
    }
    private String money(long n){return NumberFormat.getIntegerInstance(new Locale("ru")).format(n);}
    private String symbol(){return currency.equals("UZS")?"сум":currency.equals("RUB")?"₽":"$";}
    private String moneyValue(long n){return money(n)+" "+symbol();}
    private void toast(String value){Toast.makeText(this,value,Toast.LENGTH_SHORT).show();}
    private String monthString(int offset){
        Calendar c=Calendar.getInstance();c.add(Calendar.MONTH,offset);
        return new SimpleDateFormat("LLLL yyyy",new Locale("ru")).format(c.getTime());
    }
    private String monthKey(int offset){
        Calendar c=Calendar.getInstance();c.add(Calendar.MONTH,offset);
        return new SimpleDateFormat("yyyy-MM",Locale.ROOT).format(c.getTime());
    }
    private String firstDay(String yearMonth){return yearMonth+"-01";}
    private String nextMonthKey(String yearMonth){
        Calendar c=Calendar.getInstance();
        try{c.setTime(new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).parse(yearMonth+"-01"));}catch(Exception ignore){}
        c.add(Calendar.MONTH,1);
        return new SimpleDateFormat("yyyy-MM",Locale.ROOT).format(c.getTime());
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        db=new Db(this);prefs=getPreferences(0);currency=prefs.getString("currency","UZS");
        if(state!=null){activeTab=state.getInt("tab",0);monthOffset=state.getInt("month",0);statsMode=state.getInt("statsMode",0);statsOffset=state.getInt("statsOffset",0);pendingRaw=state.getString("pendingRaw","");pendingType=state.getString("pendingType","shopping");}
        render();
    }
    @Override protected void onSaveInstanceState(Bundle out){
        out.putInt("tab",activeTab);out.putInt("month",monthOffset);out.putInt("statsMode",statsMode);out.putInt("statsOffset",statsOffset);out.putString("pendingRaw",pendingRaw);out.putString("pendingType",pendingType);super.onSaveInstanceState(out);
    }
    @Override protected void onResume(){super.onResume();resumed=true;deliverVoice();}
    @Override protected void onPause(){resumed=false;super.onPause();}

    private void selectTab(int t){activeTab=t;render();}
    private void render(){
        root=col();root.setBackgroundColor(BG);setContentView(root);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body=col();pad(body,20,12);scroll.addView(body);
        try {
            if(activeTab==0)home();else if(activeTab==1)expenses();else if(activeTab==2)shopping();else stats();
        } catch(Throwable unexpected) {
            saveVoiceError(unexpected);
            body.removeAllViews();
            gap(body,18);
            body.addView(txt("Ошибка экрана. Данные не удалены.",18,WHITE,true));
            gap(body,10);
            body.addView(action("Копировать отчёт",CARD2,WHITE,()->showError()));
            gap(body,10);
            body.addView(action("Главная",GREEN,BG,()->{activeTab=0;render();}));
        }
        gap(body,22);bottomNav();
    }
    private void bottomNav(){
        LinearLayout nav=row();nav.setBackgroundColor(Color.rgb(12,24,42));pad(nav,10,9);
        for(int i=0;i<TABS.length;i++){
            final int t=i;
            LinearLayout item=col();item.setGravity(Gravity.CENTER);pad(item,1,8);
            if(i==activeTab)item.setBackground(bg(Color.rgb(24,48,79),14));
            TextView icon=txt(TAB_SYMBOLS[i],24,i==activeTab?BLUE:MUTED,true);icon.setGravity(Gravity.CENTER);item.addView(icon);
            TextView label=txt(TABS[i],11,i==activeTab?BLUE:MUTED,i==activeTab);label.setGravity(Gravity.CENTER);item.addView(label);
            nav.addView(item,new LinearLayout.LayoutParams(0,dp(64),1));
            item.setOnClickListener(v->selectTab(t));
        }
        root.addView(nav,new LinearLayout.LayoutParams(-1,-2));
    }
    private void titleBar(String label,String right,Runnable onRight){
        LinearLayout row=row();
        TextView heading=txt(label,25,WHITE,true);row.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        if(right!=null){TextView link=txt(right,21,MUTED,false);pad(link,7,8);row.addView(link);link.setOnClickListener(v->onRight.run());}
        body.addView(row);gap(body,16);
    }
    private void brandHeader(){
        LinearLayout bar=row();
        LinearLayout icon=col();icon.setGravity(Gravity.CENTER);
        icon.setBackground(grad(Color.rgb(39,196,237),Color.rgb(110,43,207),15));
        TextView symbol=txt("🛒",23,WHITE,true);symbol.setGravity(Gravity.CENTER);icon.addView(symbol);
        bar.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));
        TextView brand=txt("FinMate",29,WHITE,true);
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);bp.leftMargin=dp(12);bar.addView(brand,bp);
        TextView gear=txt("⚙",27,MUTED,false);pad(gear,9,9);bar.addView(gear);
        gear.setOnClickListener(v->settings());
        body.addView(bar);gap(body,16);
    }
    private void monthPicker(){
        LinearLayout controls=row();
        TextView left=txt("‹",34,MUTED,false);left.setGravity(Gravity.CENTER);left.setBackground(bg(CARD,50));
        controls.addView(left,new LinearLayout.LayoutParams(dp(48),dp(47)));
        left.setOnClickListener(v->{monthOffset--;render();});
        TextView month=txt(monthString(monthOffset),16,WHITE,true);month.setGravity(Gravity.CENTER);
        month.setBackground(bg(CARD,30));
        LinearLayout.LayoutParams mp=new LinearLayout.LayoutParams(0,dp(47),1);mp.leftMargin=dp(10);mp.rightMargin=dp(10);controls.addView(month,mp);
        TextView right=txt("›",34,MUTED,false);right.setGravity(Gravity.CENTER);right.setBackground(bg(CARD,50));
        controls.addView(right,new LinearLayout.LayoutParams(dp(48),dp(47)));
        right.setOnClickListener(v->{monthOffset++;render();});
        body.addView(controls);gap(body,20);
    }
    private long totalForMonth(int offset){
        String a=firstDay(monthKey(offset)),b=firstDay(nextMonthKey(monthKey(offset)));
        return db.total(a,b,resetId());
    }
    private void home(){
        brandHeader();monthPicker();
        LinearLayout hero=col();hero.setBackground(grad(Color.rgb(15,118,178),Color.rgb(35,44,117),22));pad(hero,22,21);
        hero.addView(txt("◈  Расходы за месяц",17,WHITE,false));gap(hero,9);
        long total=totalForMonth(monthOffset),prev=totalForMonth(monthOffset-1);
        hero.addView(txt(moneyValue(total),30,WHITE,true));gap(hero,10);
        String compare=prev>0?String.format(Locale.forLanguageTag("ru-RU"),"%s%.0f%% к предыдущему месяцу",total<=prev?"▼ ":"▲ ",Math.abs((total-prev)*100.0/prev)):"Учёт расходов в выбранном месяце";
        hero.addView(txt(compare,13,prev>0&&total<=prev?GREEN:WHITE,false));addCard(body,hero,15);
        LinearLayout buttons1=row();
        addWeighted(buttonTile("🎙","Добавить\nрасход",Color.rgb(9,107,76),Color.rgb(12,59,67),()->voice("expense")),buttons1,1,6);
        addWeighted(buttonTile("🛒","Список\nпокупок",Color.rgb(121,44,63),Color.rgb(72,33,48),()->selectTab(2)),buttons1,1,0);
        addCard(body,buttons1,9);
        LinearLayout buttons2=row();
        addWeighted(buttonTile("▥","Статистика",Color.rgb(82,35,160),Color.rgb(29,39,94),()->selectTab(3)),buttons2,1,6);
        addWeighted(buttonTile("▤","Все операции",Color.rgb(34,77,131),Color.rgb(21,44,87),()->selectTab(1)),buttons2,1,0);
        addCard(body,buttons2,19);
        LinearLayout heading=row();
        heading.addView(txt("Последние расходы",21,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView more=txt("Все ›",15,BLUE,true);heading.addView(more);more.setOnClickListener(v->selectTab(1));
        body.addView(heading);gap(body,12);
        renderExpenseRows(4,false);
    }
    private LinearLayout buttonTile(String ico,String name,int first,int last,Runnable click){
        LinearLayout tile=col();tile.setGravity(Gravity.CENTER);pad(tile,8,15);
        tile.setBackground(grad(first,last,18));
        TextView v=txt(ico,30,WHITE,true);v.setGravity(Gravity.CENTER);tile.addView(v);
        gap(tile,7);
        TextView nameView=txt(name,16,WHITE,true);nameView.setGravity(Gravity.CENTER);tile.addView(nameView);
        tile.setMinimumHeight(dp(130));tile.setOnClickListener(w->click.run());return tile;
    }
    private void expenses(){
        titleBar("Расходы","＋",()->expenseDialog(null,"",null));
        monthPicker();
        LinearLayout big=surface(CARD,19,16,15);
        big.addView(txt("ЗА ВЫБРАННЫЙ МЕСЯЦ",12,MUTED,true));gap(big,7);
        big.addView(txt(moneyValue(totalForMonth(monthOffset)),26,WHITE,true));addCard(body,big,12);
        addCard(body,gradientAction("＋  Добавить расход",Color.rgb(27,132,183),Color.rgb(42,77,192),()->expenseDialog(null,"",null)),12);
        addCard(body,action("🎙  Продиктовать расход",Color.rgb(17,80,76),WHITE,()->voice("expense")),14);
        if(!pendingRaw.isEmpty()&&pendingType.equals("expense"))expensePreview();
        body.addView(txt("Все операции",19,WHITE,true));gap(body,12);
        renderExpenseRows(200,true);
    }
    private void renderExpenseRows(int limit,boolean all){
        String start=firstDay(monthKey(monthOffset)),end=firstDay(nextMonthKey(monthKey(monthOffset)));
        Cursor c=db.getReadableDatabase().rawQuery("SELECT id,title,category,amount,created FROM expenses WHERE created>=? AND created<? ORDER BY id DESC LIMIT "+limit,new String[]{start,end});
        try{
            if(c.getCount()==0){body.addView(txt("Операций пока нет",15,MUTED,false));return;}
            while(c.moveToNext()){
                final long id=c.getLong(0),amount=c.getLong(3);
                final String name=c.getString(1),cat=c.getString(2),date=c.getString(4);
                LinearLayout row=row();row.setBackground(bg(CARD,17));pad(row,13,12);
                TextView ico=txt(emojiCategory(cat),21,WHITE,true);ico.setGravity(Gravity.CENTER);
                ico.setBackground(bg(Color.rgb(88,43,66),30));row.addView(ico,new LinearLayout.LayoutParams(dp(43),dp(43)));
                LinearLayout names=col();LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1);np.leftMargin=dp(11);
                names.addView(txt(name,15,WHITE,true));names.addView(txt(cat+" · "+date,11,MUTED,false));row.addView(names,np);
                row.addView(txt(moneyValue(amount),14,WHITE,true));
                row.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(name)
                    .setItems(new String[]{"Изменить","Удалить"},(d,which)->{
                        if(which==0)expenseDialog(id,name,amount);
                        else new AlertDialog.Builder(this).setTitle("Удалить расход?")
                            .setPositiveButton("Удалить",(a,b)->{db.getWritableDatabase().delete("expenses","id=?",new String[]{""+id});render();})
                            .setNegativeButton("Отмена",null).show();
                    }).show());
                addCard(body,row,8);
            }
        }finally{c.close();}
    }
    private String emojiCategory(String cat){
        if(cat.contains("Продукты"))return "🛒";
        if(cat.contains("Автомобиль"))return "⛽";
        if(cat.contains("Кафе"))return "🍽";
        if(cat.contains("Связь"))return "📱";
        if(cat.contains("Дом")||cat.contains("Коммун"))return "⌂";
        return "◈";
    }
    private void expenseDialog(Long id,String name,Long amount){
        LinearLayout form=col();pad(form,18,12);
        EditText label=input("Наименование расхода");label.setText(name);form.addView(label);gap(form,10);
        EditText sum=input("Сумма");sum.setInputType(InputType.TYPE_CLASS_NUMBER);
        if(amount!=null)sum.setText(""+amount);form.addView(sum);gap(form,10);
        Spinner select=new Spinner(this);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,CATEGORIES);
        select.setAdapter(adapter);form.addView(select);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(id==null?"Добавить расход":"Изменить расход")
            .setView(form).setPositiveButton("Сохранить",null).setNegativeButton("Отмена",null).create();
        dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(w->{
            String n=label.getText().toString().trim();
            long value;
            try{value=Long.parseLong(sum.getText().toString().replaceAll("\\s",""));}catch(Exception ex){sum.setError("Введи сумму цифрами");return;}
            if(n.isEmpty()||value<=0){label.setError("Введи наименование и положительную сумму");return;}
            ContentValues cv=new ContentValues();cv.put("title",n);cv.put("amount",value);cv.put("category",CATEGORIES[select.getSelectedItemPosition()]);
            cv.put("created",new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date()));
            if(id==null)db.getWritableDatabase().insert("expenses",null,cv);
            else db.getWritableDatabase().update("expenses",cv,"id=?",new String[]{""+id});
            pendingRaw="";dialog.dismiss();render();
        }));dialog.show();
    }
    private void shopping(){
        LinearLayout header=row();
        header.addView(txt("Список покупок",25,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView clean=txt("♲",23,MUTED,false);pad(clean,12,10);header.addView(clean);
        clean.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("Очистить отмеченные?")
          .setNegativeButton("Отмена",null)
          .setPositiveButton("Удалить",(a,b)->{db.getWritableDatabase().delete("shopping","checked=1",null);render();}).show());
        body.addView(header);gap(body,18);
        Cursor count=db.getReadableDatabase().rawQuery("SELECT COUNT(*),COALESCE(SUM(checked),0) FROM shopping",null);
        int all=0,done=0;
        try{if(count.moveToFirst()){all=count.getInt(0);done=count.getInt(1);}}finally{count.close();}
        LinearLayout progress=row();
        progress.addView(txt(done+" из "+all,16,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        progress.addView(txt(all==0?"0%":Math.round(done*100f/all)+"%",15,WHITE,true));body.addView(progress);gap(body,9);
        LinearLayout bar=col();bar.setBackground(bg(CARD,10));
        View fill=new View(this);fill.setBackground(bg(GREEN,10));
        LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,dp(8));
        // ProgressBar handles dynamic width and accessibility.
        ProgressBar pb=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        pb.setMax(Math.max(1,all));pb.setProgress(done);
        pb.setProgressTintList(android.content.res.ColorStateList.valueOf(GREEN));
        pb.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(CARD2));
        body.addView(pb,new LinearLayout.LayoutParams(-1,dp(8)));gap(body,19);
        if(all==0)body.addView(txt("Список пока пуст. Добавь товары голосом или текстом.",14,MUTED,false));
        Cursor c=db.getReadableDatabase().rawQuery("SELECT id,name,checked FROM shopping ORDER BY checked ASC,id DESC",null);
        try{
            while(c.moveToNext()){
                final long id=c.getLong(0);String name=c.getString(1);boolean checked=c.getInt(2)==1;
                LinearLayout item=row();pad(item,5,8);
                CheckBox box=new CheckBox(this);box.setButtonTintList(android.content.res.ColorStateList.valueOf(GREEN));
                box.setText(name);box.setTextSize(16);box.setTextColor(checked?MUTED:WHITE);box.setChecked(checked);
                item.addView(box,new LinearLayout.LayoutParams(0,-2,1));
                box.setOnCheckedChangeListener((v,value)->{
                    ContentValues x=new ContentValues();x.put("checked",value?1:0);
                    db.getWritableDatabase().update("shopping",x,"id=?",new String[]{""+id});render();
                });
                TextView del=txt("×",24,MUTED,false);pad(del,10,7);item.addView(del);
                del.setOnClickListener(v->{db.getWritableDatabase().delete("shopping","id=?",new String[]{""+id});render();});
                body.addView(item);
                View divider=new View(this);divider.setBackgroundColor(Color.rgb(26,40,58));
                body.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
            }
        }finally{c.close();}
        gap(body,20);
        addCard(body,gradientAction("🎙  Добавить голосом",Color.rgb(110,44,210),Color.rgb(27,85,185),()->voice("shopping")),12);
        if(!pendingRaw.isEmpty()&&pendingType.equals("shopping"))shoppingPreview();
        LinearLayout manual=surface(CARD,18,13,13);
        manual.addView(txt("Добавить вручную",15,WHITE,true));gap(manual,10);
        EditText text=input("Хлеб, молоко 2 л, яйца");
        manual.addView(text);gap(manual,10);
        manual.addView(action("+  Разобрать список",Color.rgb(35,174,118),BG,()->{
            String raw=text.getText().toString().trim();
            if(raw.isEmpty()){text.setError("Сначала введи товары");return;}
            pendingRaw=raw;pendingType="shopping";
            safeRenderAfterShopping();
        }));
        addCard(body,manual,10);
        String err=prefs.getString("voice_error","");
        if(!err.isEmpty()){
            TextView diag=txt("⚠ Отчёт о последней ошибке диктовки",12,MUTED,false);
            body.addView(diag);diag.setOnClickListener(v->showError());
        }
    }
    private void shoppingPreview(){
        ArrayList<String> parts;
        try{parts=ShoppingParser.parse(pendingRaw);}
        catch(Throwable error){saveVoiceError(error);parts=new ArrayList<>();parts.add(pendingRaw);}
        LinearLayout panel=surface(Color.rgb(23,41,65),20,14,15);
        panel.addView(txt("✓  Распознано "+parts.size()+" товаров",15,GREEN,true));gap(panel,8);
        panel.addView(txt("Каждая строка — отдельный товар. Можно исправить.",12,MUTED,false));gap(panel,12);
        EditText edit=input("Один товар на строку");
        edit.setSingleLine(false);edit.setMinLines(3);edit.setMaxLines(10);
        edit.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        edit.setText(android.text.TextUtils.join("\n",parts));
        panel.addView(edit);gap(panel,12);
        LinearLayout buttons=row();
        addWeighted(action("Изменить",CARD2,WHITE,()->edit.requestFocus()),buttons,1,7);
        addWeighted(action("Добавить все",GREEN,BG,()->{
            ArrayList<String> values=new ArrayList<>();
            for(String entry:edit.getText().toString().split("\\r?\\n")){
                String value=entry.trim();if(!value.isEmpty())values.add(value);
            }
            if(values.isEmpty()){toast("Список пуст");return;}
            if(addShoppingSafe(values)){
                pendingRaw="";toast("Добавлено товаров: "+values.size());
                safeRenderAfterShopping();
            }
        }),buttons,1.4f,0);
        panel.addView(buttons);gap(panel,8);
        TextView cancel=txt("Отмена",13,MUTED,false);cancel.setGravity(Gravity.CENTER);
        panel.addView(cancel);cancel.setOnClickListener(v->{pendingRaw="";render();});
        addCard(body,panel,13);
    }
    private boolean addShoppingSafe(ArrayList<String> entries) {
        SQLiteDatabase database=null;
        try {
            database=db.getWritableDatabase();
            database.beginTransaction();
            for(String value:entries) {
                if(value==null || value.trim().isEmpty()) continue;
                ContentValues record=new ContentValues();
                record.put("name",value.trim());
                record.put("checked",0);
                long inserted=database.insertOrThrow("shopping",null,record);
                if(inserted<0)throw new SQLiteException("Не удалось сохранить товар");
            }
            database.setTransactionSuccessful();
            return true;
        }catch(Exception ex){
            saveVoiceError(ex);
            toast("Ошибка сохранения. Нажми Настройки → Отчёт об ошибках");
            return false;
        }finally{
            if(database!=null && database.inTransaction()) database.endTransaction();
        }
    }
    private void safeRenderAfterShopping() {
        try { render(); }
        catch(Throwable ex) {
            saveVoiceError(ex);
            toast("Ошибка интерфейса. Данные сохранены, открой отчёт об ошибках.");
        }
    }
    private void expensePreview(){
        LinearLayout panel=surface(CARD2,17,13,13);
        panel.addView(txt("Распознано: "+pendingRaw,15,WHITE,false));gap(panel,9);
        final String raw=pendingRaw;
        panel.addView(action("Проверить и записать расход",GREEN,BG,()->{
            Matcher m=Pattern.compile("(?iu)(?:на\\s+)?(\\d[\\d\\s]*)\\s*(?:сум|сумов|рубл[ьяей]*)?\\s*$").matcher(raw);
            Long sum=null;String title=raw;
            if(m.find()){try{sum=Long.parseLong(m.group(1).replaceAll("\\s",""));title=raw.substring(0,m.start()).trim();}catch(Exception ignore){}}
            expenseDialog(null,title,sum);
        }));
        addCard(body,panel,10);
    }
    private void stats(){
        titleBar("Статистика",null,null);
        LinearLayout tabs=row();String[] modes={"Месяц","Неделя","День"};
        for(int i=0;i<3;i++){
            final int m=i;TextView b=txt(modes[i],15,statsMode==i?WHITE:MUTED,statsMode==i);
            b.setGravity(Gravity.CENTER);pad(b,8,13);b.setBackground(bg(statsMode==i?Color.rgb(86,59,206):CARD,22));
            tabs.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->{statsMode=m;statsOffset=0;render();});
        }
        addCard(body,tabs,13);
        String[] range=statsRange();
        LinearLayout period=row();
        TextView left=txt("‹",29,MUTED,false);pad(left,13,7);period.addView(left);
        TextView caption=txt(range[2],16,WHITE,true);caption.setGravity(Gravity.CENTER);
        period.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
        TextView right=txt("›",29,MUTED,false);pad(right,13,7);period.addView(right);
        left.setOnClickListener(v->{statsOffset--;render();});
        right.setOnClickListener(v->{statsOffset++;render();});
        addCard(body,period,12);
        ArrayList<String> categories=new ArrayList<>();ArrayList<Long> amounts=new ArrayList<>();
        Cursor c=db.getReadableDatabase().rawQuery(
            "SELECT category,COALESCE(SUM(amount),0) FROM expenses WHERE created>=? AND created<? AND id>? GROUP BY category ORDER BY SUM(amount) DESC",
            new String[]{range[0],range[1],""+resetId()});
        long total=0;
        try{while(c.moveToNext()){categories.add(c.getString(0));long n=c.getLong(1);amounts.add(n);total+=n;}}finally{c.close();}
        LinearLayout graph=surface(CARD,20,15,13);
        graph.addView(txt("Куда уходят деньги",18,WHITE,true));
        graph.addView(new DonutChartView(this,amounts,moneyValue(total)),new LinearLayout.LayoutParams(-1,dp(245)));
        if(categories.isEmpty()){
            TextView empty=txt("Пока нет расходов",14,MUTED,false);empty.setGravity(Gravity.CENTER);graph.addView(empty);
        }
        for(int i=0;i<categories.size();i++){
            LinearLayout line=row();
            TextView color=txt("●",20,DonutChartView.color(i),true);line.addView(color);
            LinearLayout names=col();LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1);np.leftMargin=dp(9);
            names.addView(txt(categories.get(i),14,WHITE,true));
            names.addView(txt(String.format(new Locale("ru"),"%.0f%%",total==0?0:100.0*amounts.get(i)/total),12,MUTED,false));
            line.addView(names,np);line.addView(txt(moneyValue(amounts.get(i)),14,WHITE,true));
            graph.addView(line);gap(graph,10);
        }
        addCard(body,graph,15);
        LinearLayout trend=surface(CARD,20,14,15);
        trend.addView(txt("Динамика расходов",18,WHITE,true));gap(trend,10);
        long[] values=new long[6];String[] labels=new String[6];
        for(int i=0;i<6;i++){
            int offset=-5+i;String mk=monthKey(offset),next=nextMonthKey(mk);
            values[i]=db.total(firstDay(mk),firstDay(next),resetId());
            String str=monthString(offset);labels[i]=str.substring(0,Math.min(3,str.length()));
        }
        trend.addView(new BarChart(this,values,labels),new LinearLayout.LayoutParams(-1,dp(170)));
        addCard(body,trend,15);
        LinearLayout reset=surface(Color.rgb(49,25,43),18,15,15);
        reset.addView(txt("♲   Сброс статистики     ›",16,Color.rgb(255,108,130),true));
        reset.setOnClickListener(v->confirmReset());
        addCard(body,reset,12);
        body.addView(txt("Сброс обнуляет расчётные показатели. Записи расходов и список покупок сохраняются.",12,MUTED,false));
        gap(body,14);
        body.addView(action("⬇  Экспорт расходов CSV",CARD2,WHITE,()->exportCsv()));
    }
    private String[] statsRange(){
        Calendar start=Calendar.getInstance(),end=Calendar.getInstance();
        if(statsMode==0){
            start.add(Calendar.MONTH,statsOffset);
            start.set(Calendar.DAY_OF_MONTH,1);
            zero(start);end=(Calendar)start.clone();end.add(Calendar.MONTH,1);
            return new String[]{day(start),day(end),new SimpleDateFormat("LLLL yyyy",new Locale("ru")).format(start.getTime())};
        }
        if(statsMode==1){
            start.add(Calendar.WEEK_OF_YEAR,statsOffset);
            start.setFirstDayOfWeek(Calendar.MONDAY);start.set(Calendar.DAY_OF_WEEK,Calendar.MONDAY);
            zero(start);end=(Calendar)start.clone();end.add(Calendar.DAY_OF_YEAR,7);
            Calendar last=(Calendar)end.clone();last.add(Calendar.DAY_OF_YEAR,-1);
            return new String[]{day(start),day(end),new SimpleDateFormat("dd.MM",Locale.ROOT).format(start.getTime())+" – "+new SimpleDateFormat("dd.MM.yyyy",Locale.ROOT).format(last.getTime())};
        }
        start.add(Calendar.DAY_OF_YEAR,statsOffset);zero(start);
        end=(Calendar)start.clone();end.add(Calendar.DAY_OF_YEAR,1);
        return new String[]{day(start),day(end),new SimpleDateFormat("dd MMMM yyyy",new Locale("ru")).format(start.getTime())};
    }
    private void zero(Calendar c){c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);}
    private String day(Calendar c){return new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(c.getTime());}
    private void confirmReset(){
        new AlertDialog.Builder(this).setTitle("Сбросить статистику?")
            .setMessage("Все графики и итоги начнут считаться заново. История операций и список покупок останутся на телефоне.")
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Сбросить",(d,w)->{
                prefs.edit().putLong("stats_reset_after_id",db.latestId()).apply();render();toast("Статистика сброшена");
            }).show();
    }
    private void settings(){
        new AlertDialog.Builder(this).setTitle("FinMate • Настройки")
            .setItems(new String[]{"Валюта: "+currency,"Экспорт расходов CSV","Отчёт об ошибках"},
                (d,i)->{if(i==0)currencyDialog();else if(i==1)exportCsv();else showError();}).show();
    }
    private void currencyDialog(){
        String[] currencies={"UZS","RUB","USD"};
        new AlertDialog.Builder(this).setTitle("Валюта")
            .setItems(currencies,(d,i)->{
                String newVal=currencies[i];
                if(db.latestId()>0&&!newVal.equals(currency)){
                    new AlertDialog.Builder(this).setTitle("Проверка валюты")
                        .setMessage("Название валюты изменится без пересчёта старых сумм. Продолжить?")
                        .setPositiveButton("Продолжить",(d2,w)->{currency=newVal;prefs.edit().putString("currency",currency).apply();render();})
                        .setNegativeButton("Отмена",null).show();
                }else{currency=newVal;prefs.edit().putString("currency",currency).apply();render();}
            }).show();
    }
    private void exportCsv(){
        try{
            StringBuilder s=new StringBuilder("\uFEFFdate,category,title,amount,currency\n");
            Cursor c=db.getReadableDatabase().rawQuery("SELECT created,category,title,amount FROM expenses ORDER BY id",null);
            try{while(c.moveToNext()){
                s.append(escape(c.getString(0))).append(",").append(escape(c.getString(1))).append(",").append(escape(c.getString(2))).append(",").append(c.getLong(3)).append(",").append(currency).append("\n");
            }}finally{c.close();}
            Intent send=new Intent(Intent.ACTION_SEND);send.setType("text/csv");
            send.putExtra(Intent.EXTRA_TEXT,s.toString());send.putExtra(Intent.EXTRA_SUBJECT,"FinMate expenses");
            startActivity(Intent.createChooser(send,"Экспорт расходов"));
        }catch(Exception e){toast("Не удалось экспортировать расходы");}
    }
    private String escape(String s){return "\""+s.replace("\"","\"\"")+"\"";}
    private void voice(String mode){
        voiceMode=mode;prefs.edit().putString("voice_mode",mode).apply();
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU");
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT,mode.equals("shopping")?"Продиктуй товары":"Назови расход и сумму");
        try{startActivityForResult(i,VOICE_REQUEST);}
        catch(Exception ex){saveVoiceError(ex);toast("Распознавание недоступно, используй текст");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=VOICE_REQUEST||result!=RESULT_OK||data==null)return;
        try{
            ArrayList<String> results=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(results==null||results.isEmpty()||results.get(0)==null||results.get(0).trim().isEmpty()){
                toast("Речь не распознана");return;
            }
            pendingRaw=results.get(0).trim();
            if(pendingRaw.length()>4000)pendingRaw=pendingRaw.substring(0,4000);
            pendingType=prefs.getString("voice_mode","shopping");
            voicePending=true;
            deliverVoice();
        }catch(Throwable ex){saveVoiceError(ex);toast("Ошибка разбора речи; воспользуйся вводом вручную");}
    }
    private void deliverVoice(){
        if(!resumed||!voicePending)return;
        voicePending=false;
        handler.post(()->{
            if(isFinishing()||isDestroyed()){voicePending=true;return;}
            try{
                activeTab=pendingType.equals("shopping")?2:1;
                render();
            }catch(Throwable e){
                saveVoiceError(e);
                // Never open another dialog during Activity resume; preserve transcript.
                pendingRaw="";toast("Ошибка распознавания. Запись не сохранена");
                try{render();}catch(Throwable ignored){}
            }
        });
    }
    private void saveVoiceError(Throwable e){
        try{
            java.io.StringWriter w=new java.io.StringWriter();e.printStackTrace(new java.io.PrintWriter(w));
            String msg=w.toString();if(msg.length()>3500)msg=msg.substring(0,3500);
            prefs.edit().putString("voice_error",msg).apply();
            android.util.Log.e("FinMate","Voice handling error",e);
        }catch(Throwable ignored){}
    }
    private void showError(){
        String report=prefs.getString("voice_error","Пока ошибок не зафиксировано");
        new AlertDialog.Builder(this).setTitle("Диагностика диктовки").setMessage(report)
            .setPositiveButton("Копировать",(d,w)->{
                android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
                if(c!=null){c.setPrimaryClip(ClipData.newPlainText("FinMate voice error",report));toast("Отчёт скопирован");}
            }).setNegativeButton("Закрыть",null).show();
    }
    private static class Db extends SQLiteOpenHelper {
        Db(Context context){super(context,"finmate.db",null,1);}
        @Override public void onCreate(SQLiteDatabase db){
            db.execSQL("CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,category TEXT NOT NULL,amount INTEGER NOT NULL,created TEXT NOT NULL)");
            db.execSQL("CREATE TABLE shopping(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,checked INTEGER NOT NULL DEFAULT 0)");
        }
        @Override public void onUpgrade(SQLiteDatabase db,int from,int to){}
        long latestId(){
            Cursor c=getReadableDatabase().rawQuery("SELECT COALESCE(MAX(id),0) FROM expenses",null);
            try{return c.moveToFirst()?c.getLong(0):0;}finally{c.close();}
        }
        long total(String from,String to,long reset){
            Cursor c=getReadableDatabase().rawQuery("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE created>=? AND created<? AND id>?",new String[]{from,to,""+reset});
            try{return c.moveToFirst()?c.getLong(0):0;}finally{c.close();}
        }
    }
    private final class BarChart extends View{
        private final long[] vals;private final String[] labels;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        BarChart(Context c,long[] values,String[] captions){super(c);vals=values;labels=captions;}
        @Override protected void onDraw(Canvas cv){
            super.onDraw(cv);
            float h=getHeight()-dp(27),step=getWidth()/6f;
            long max=1;for(long v:vals)max=Math.max(max,v);
            for(int i=0;i<6;i++){
                float bar=step*0.5f,x=i*step+(step-bar)/2;
                float height=(h-dp(10))*vals[i]/(float)max;
                p.setColor(i==5?GREEN:Color.rgb(104,142,213));
                cv.drawRoundRect(x,h-height,x+bar,h,dp(5),dp(5),p);
                p.setColor(MUTED);p.setTextSize(dp(11));p.setTextAlign(Paint.Align.CENTER);
                cv.drawText(labels[i],i*step+step/2,h+dp(17),p);
            }
        }
    }
}