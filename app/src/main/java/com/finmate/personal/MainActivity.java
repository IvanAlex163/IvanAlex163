package com.finmate.personal;

import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.speech.RecognizerIntent;
import android.view.*;
import android.widget.*;
import java.text.*;
import java.util.*;
import java.util.regex.*;

public class MainActivity extends Activity {
    private static final int VOICE_REQUEST = 50;
    private static final int BG = Color.rgb(12,17,30), CARD=Color.rgb(25,33,49), FG=Color.WHITE;
    private static final int MUTED=Color.rgb(155,169,188), ACCENT=Color.rgb(57,213,168);
    private Db db;
    private LinearLayout root, body, top;
    private String tab="Расходы", currency="UZS", pendingVoice="";
    private final String[] cats={"Продукты","Кафе","Автомобиль","Дом","Здоровье","Одежда","Подписки","Развлечения","Транспорт","Другое"};
    private final String[] tabs={"Расходы","Список","Статистика"};
    private int dp(float n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    @Override public void onCreate(Bundle state) {
        super.onCreate(state); getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        db=new Db(this); currency=getPreferences(0).getString("currency","UZS"); show();
    }
    private GradientDrawable shape(int color,int rad){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(rad));return d;}
    private TextView text(String s,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return v;
    }
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(0);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void pad(View v,int a){v.setPadding(dp(a),dp(a),dp(a),dp(a));}
    private void space(LinearLayout l,int h){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void card(LinearLayout target,View content){LinearLayout outer=vertical();outer.setBackground(shape(CARD,18));pad(outer,16);outer.addView(content);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);target.addView(outer,p);}
    private Button button(String label,Runnable click) {
        Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextSize(14);b.setTextColor(BG);b.setBackground(shape(ACCENT,13));b.setOnClickListener(v->click.run());return b;
    }
    private EditText field(String hint) {
        EditText e=new EditText(this);e.setSingleLine(true);e.setTextColor(FG);e.setHintTextColor(MUTED);e.setHint(hint);e.setTextSize(16);
        e.setBackground(shape(Color.rgb(38,48,68),10));pad(e,12);return e;
    }
    private void show(){
        root=vertical();root.setBackgroundColor(BG);pad(root,18);setContentView(root);
        top=vertical();root.addView(top);
        TextView title=text("FinMate",30,FG,true);top.addView(title);
        TextView sub=text("Личные финансы • данные только на телефоне",12,MUTED,false);top.addView(sub);
        space(top,16);
        LinearLayout nav=horizontal();
        for(String name:tabs){
            TextView t=text(name,13,tab.equals(name)?BG:FG,tab.equals(name));
            t.setGravity(Gravity.CENTER);pad(t,12);t.setBackground(shape(tab.equals(name)?ACCENT:CARD,12));
            LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,-2,1);np.rightMargin=dp(4);nav.addView(t,np);
            t.setOnClickListener(v->{tab=name;show();});
        }
        top.addView(nav);space(top,18);
        ScrollView sc=new ScrollView(this);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        body=vertical();sc.setFillViewport(true);sc.addView(body);
        if(tab.equals("Расходы")) expenses();
        if(tab.equals("Список")) shopping();
        if(tab.equals("Статистика")) stats();
    }
    private void expenses(){
        LinearLayout hero=vertical();hero.addView(text("ПОТРАЧЕНО В ЭТОМ МЕСЯЦЕ",12,MUTED,true));
        hero.addView(text(money(db.monthTotal())+" "+currency,28,FG,true));space(hero,10);
        hero.addView(button("🎙  Продиктовать расход",()->voice("expense")));card(body,hero);
        LinearLayout tools=horizontal();
        Button add=button("+ Добавить расход",()->expenseDialog(null,null,null));
        tools.addView(add,new LinearLayout.LayoutParams(0,dp(52),1));
        spaceHorizontal(tools,8);
        Button curr=button(currency,()->currencyDialog());tools.addView(curr,new LinearLayout.LayoutParams(0,dp(52),.5f));
        body.addView(tools);space(body,18);
        body.addView(text("Последние операции",19,FG,true));space(body,8);
        Cursor c=db.getReadableDatabase().rawQuery("SELECT id,title,category,amount,created FROM expenses ORDER BY id DESC LIMIT 50",null);
        try{
            while(c.moveToNext()){
                final long id=c.getLong(0);String title=c.getString(1),category=c.getString(2);long amount=c.getLong(3);String date=c.getString(4);
                LinearLayout r=horizontal();LinearLayout labels=vertical();labels.addView(text(title,16,FG,true));
                labels.addView(text(category+" • "+date,12,MUTED,false));
                r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));r.addView(text(money(amount),16,ACCENT,true));
                card(body,r);r.setOnClickListener(v->editExpense(id,title,category,amount));
            }
            if(c.getCount()==0)body.addView(text("Пока нет расходов. Нажми «Добавить расход» или микрофон.",14,MUTED,false));
        }finally{c.close();}
    }
    private void editExpense(long id,String title,String cat,long amount){
        new AlertDialog.Builder(this).setTitle(title).setItems(new String[]{"Редактировать","Удалить"},(d,w)->{
            if(w==0)expenseDialog(id,title,amount);
            else new AlertDialog.Builder(this).setMessage("Удалить операцию?").setPositiveButton("Удалить",(a,b)->{db.getWritableDatabase().delete("expenses","id=?",new String[]{""+id});show();}).setNegativeButton("Отмена",null).show();
        }).show();
    }
    private void expenseDialog(Long id,String preset,Long presetAmount){
        LinearLayout content=vertical();pad(content,16);
        EditText name=field("На что потратил?");if(preset!=null)name.setText(preset);content.addView(name);space(content,10);
        EditText amt=field("Сумма (например 250000)");amt.setInputType(2);
        if(presetAmount!=null)amt.setText(""+presetAmount);content.addView(amt);space(content,10);
        Spinner spinner=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,cats);spinner.setAdapter(adapter);content.addView(spinner);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(id==null?"Новый расход":"Изменить расход").setView(content)
            .setPositiveButton("Сохранить",null).setNegativeButton("Отмена",null).create();
        dialog.setOnShowListener(x->dialog.getButton(-1).setOnClickListener(v->{
            long value;try{value=Long.parseLong(amt.getText().toString().trim().replace(" ",""));}catch(Exception e){amt.setError("Укажи сумму цифрами");return;}
            String n=name.getText().toString().trim();if(n.isEmpty()||value<=0){name.setError("Укажи покупку и положительную сумму");return;}
            ContentValues cv=new ContentValues();cv.put("title",n);cv.put("category",cats[spinner.getSelectedItemPosition()]);cv.put("amount",value);
            cv.put("created",new SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(new Date()));
            if(id==null)db.getWritableDatabase().insert("expenses",null,cv);
            else db.getWritableDatabase().update("expenses",cv,"id=?",new String[]{""+id});
            dialog.dismiss();show();
        }));
        dialog.show();
    }
    private void shopping(){
        LinearLayout section=vertical();section.addView(text("Список покупок",24,FG,true));
        section.addView(text("Отмечай товары прямо в магазине",13,MUTED,false));space(section,12);
        section.addView(button("🎙  Добавить голосом",()->voice("shopping")));space(section,8);
        EditText input=field("Например: хлеб, молоко 2 л, яйца");
        section.addView(input);space(section,8);
        section.addView(button("+ Добавить товары",()->{addItems(input.getText().toString());show();}));card(body,section);
        Cursor c=db.getReadableDatabase().rawQuery("SELECT id,name,checked FROM shopping ORDER BY checked,id DESC",null);
        int all=0,done=0;
        try{
            while(c.moveToNext()){
                all++;if(c.getInt(2)>0)done++;
                long id=c.getLong(0);String name=c.getString(1);boolean checked=c.getInt(2)>0;
                LinearLayout r=horizontal();CheckBox box=new CheckBox(this);box.setButtonTintList(android.content.res.ColorStateList.valueOf(ACCENT));box.setChecked(checked);
                box.setText(name);box.setTextSize(16);box.setTextColor(checked?MUTED:FG);
                r.addView(box,new LinearLayout.LayoutParams(0,-2,1));
                TextView delete=text("✕",22,MUTED,false);pad(delete,7);r.addView(delete);
                box.setOnCheckedChangeListener((v,isChecked)->{ContentValues cv=new ContentValues();cv.put("checked",isChecked?1:0);db.getWritableDatabase().update("shopping",cv,"id=?",new String[]{""+id});show();});
                delete.setOnClickListener(v->{db.getWritableDatabase().delete("shopping","id=?",new String[]{""+id});show();});
                card(body,r);
            }
        }finally{c.close();}
        body.addView(text("Куплено: "+done+" из "+all,14,ACCENT,true));space(body,8);
        if(all>0)body.addView(button("Очистить отмеченные",()->{
            db.getWritableDatabase().delete("shopping","checked=1",null);show();
        }));
    }
    private void spaceHorizontal(LinearLayout l,int w){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(dp(w),1));}
    private void stats(){
        body.addView(text("Статистика расходов",24,FG,true));
        space(body,6);
        body.addView(text("Категории за текущий месяц",13,MUTED,false));
        space(body,14);
        long afterId=getPreferences(0).getLong("stats_reset_after_id",0L);
        ArrayList<String> labels=new ArrayList<>();
        ArrayList<Long> amounts=new ArrayList<>();
        String month=new SimpleDateFormat("yyyy-MM",Locale.ROOT).format(new Date())+"-01";
        Cursor c=db.getReadableDatabase().rawQuery(
            "SELECT category,SUM(amount) FROM expenses WHERE created>=? AND id>? GROUP BY category ORDER BY SUM(amount) DESC",
            new String[]{month,Long.toString(afterId)});
        long total=0;
        try{
            while(c.moveToNext()){
                labels.add(c.getString(0));
                long value=c.getLong(1);
                amounts.add(value);
                total+=value;
            }
        }finally{c.close();}
        LinearLayout display=vertical();
        display.addView(text("Куда уходят деньги",18,FG,true));
        space(display,8);
        display.addView(new DonutChartView(this,amounts,money(total)+" "+currency),
            new LinearLayout.LayoutParams(-1,dp(250)));
        space(display,8);
        if(labels.isEmpty()){
            TextView empty=text("Пока нет расходов для диаграммы",14,MUTED,false);
            empty.setGravity(Gravity.CENTER);display.addView(empty);
        }else{
            for(int i=0;i<labels.size();i++){
                LinearLayout line=horizontal();
                line.addView(text("●",18,DonutChartView.color(i),true));
                spaceHorizontal(line,10);
                LinearLayout names=vertical();
                names.addView(text(labels.get(i),15,FG,true));
                double part=total==0?0:amounts.get(i)*100.0/total;
                names.addView(text(String.format(Locale.forLanguageTag("ru-RU"),"%.1f%%",part),12,MUTED,false));
                line.addView(names,new LinearLayout.LayoutParams(0,-2,1));
                line.addView(text(money(amounts.get(i))+" "+currency,14,FG,true));
                display.addView(line);
                space(display,13);
            }
        }
        card(body,display);
        body.addView(button("Экспорт расходов CSV",()->exportCsv()));
        space(body,11);
        Button reset=button("↺  Сбросить статистику",()->confirmResetStats());
        reset.setTextColor(Color.WHITE);
        reset.setBackground(shape(Color.rgb(136,41,55),13));
        body.addView(reset);
        space(body,10);
        body.addView(text("Сброс обнулит диаграмму и статистику с текущего момента. История расходов и список покупок сохранятся.",12,MUTED,false));
    }
    private void confirmResetStats(){
        new AlertDialog.Builder(this)
            .setTitle("Сбросить статистику?")
            .setMessage("Графики и итоги будут считаться заново, начиная со следующего расхода. История операций и список покупок НЕ удаляются.")
            .setNegativeButton("Отмена",null)
            .setPositiveButton("Сбросить",(d,w)->{
                getPreferences(0).edit().putLong("stats_reset_after_id",db.getLastExpenseId()).apply();
                show();
                toast("Статистика сброшена, операции сохранены");
            }).show();
    }
    private void exportCsv(){
        try{
            StringBuilder sb=new StringBuilder("\uFEFFdate,category,title,amount,currency\n");
            Cursor c=db.getReadableDatabase().rawQuery("SELECT created,category,title,amount FROM expenses ORDER BY created",null);
            try{while(c.moveToNext()){
                sb.append(csv(c.getString(0))).append(',').append(csv(c.getString(1))).append(',').append(csv(c.getString(2))).append(',').append(c.getLong(3)).append(',').append(currency).append('\n');
            }}finally{c.close();}
            Intent send=new Intent(Intent.ACTION_SEND);send.setType("text/csv");send.putExtra(Intent.EXTRA_TEXT,sb.toString());send.putExtra(Intent.EXTRA_SUBJECT,"FinMate expenses.csv");startActivity(Intent.createChooser(send,"Экспортировать расходы"));
        }catch(Exception e){toast("Ошибка экспорта: "+e.getMessage());}
    }
    private String csv(String s){return "\""+s.replace("\"","\"\"")+"\"";}
    private String money(long v){return NumberFormat.getIntegerInstance(new Locale("ru")).format(v);}
    private void currencyDialog(){new AlertDialog.Builder(this).setTitle("Основная валюта").setItems(new String[]{"UZS","RUB","USD"},(d,i)->{
        String next=new String[]{"UZS","RUB","USD"}[i];
        if(db.getExpenseCount()>0 && !currency.equals(next)){
            new AlertDialog.Builder(this).setTitle("Внимание").setMessage("Смена валюты изменит подпись существующих сумм без конвертации. Продолжить?")
                .setPositiveButton("Да",(a,b)->{saveCurrency(next);}).setNegativeButton("Нет",null).show();
        }else saveCurrency(next);
    }).show();}
    private void saveCurrency(String val){currency=val;getPreferences(0).edit().putString("currency",val).apply();show();}
    private String voiceMode="expense";
    private void voice(String mode){
        voiceMode=mode;
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"ru-RU");
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT,mode.equals("expense")?"Назови покупку и сумму":"Назови товары");
        try{startActivityForResult(i,VOICE_REQUEST);}catch(Exception e){toast("Распознавание речи недоступно. Используй текстовый ввод.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==VOICE_REQUEST&&result==RESULT_OK&&data!=null){
            ArrayList<String> matches=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if(matches!=null&&!matches.isEmpty()){
                if(voiceMode.equals("shopping"))reviewShopping(matches.get(0));else reviewExpense(matches.get(0));
            }
        }
    }
    private void reviewShopping(String raw){
        ArrayList<String> proposed=ShoppingParser.parse(raw);
        LinearLayout holder=vertical();pad(holder,16);
        holder.addView(text("Каждый товар — отдельная строка. Исправь разделение перед сохранением.",13,MUTED,false));
        space(holder,10);
        EditText e=field("Молоко 2 л\nХлеб\nЯйца 10 шт.");
        e.setSingleLine(false);
        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT |
            android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE |
            android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setMinLines(5);e.setMaxLines(12);e.setHorizontallyScrolling(false);
        e.setText(android.text.TextUtils.join("\n",proposed));
        holder.addView(e);space(holder,10);
        holder.addView(text("Найдено позиций: "+proposed.size(),12,ACCENT,false));
        new AlertDialog.Builder(this).setTitle("Проверь список покупок").setView(holder)
            .setPositiveButton("Добавить",(d,w)->{
                int count=0;
                for(String line:e.getText().toString().split("\\r?\\n")){
                    String value=line.trim();
                    if(value.isEmpty())continue;
                    ContentValues cv=new ContentValues();
                    cv.put("name",value);cv.put("checked",0);
                    db.getWritableDatabase().insert("shopping",null,cv);
                    count++;
                }
                toast("Добавлено товаров: "+count);show();
            }).setNegativeButton("Отмена",null).show();
    }
    private void addItems(String raw){
        for(String value:ShoppingParser.parse(raw)){
            ContentValues cv=new ContentValues();
            cv.put("name",value);cv.put("checked",0);
            db.getWritableDatabase().insert("shopping",null,cv);
        }
    }
    private void reviewExpense(String raw){
        Pattern p=Pattern.compile("(?iu)(?:на\\s+)?(\\d[\\d\\s]*)\\s*(?:сум|сумов|рубл[ьяей]*|р\\b)?\\s*$");
        Matcher m=p.matcher(raw.trim());String name=raw;Long amt=null;
        if(m.find()){try{amt=Long.parseLong(m.group(1).replace(" ",""));name=raw.substring(0,m.start()).trim();}catch(Exception ignore){}}
        if(amt==null){toast("Сумму нужно указать цифрами. Проверь распознанный текст.");}
        expenseDialog(null,name,amt);
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    static class Db extends SQLiteOpenHelper{
        Db(Context c){super(c,"finmate.db",null,1);}
        @Override public void onCreate(SQLiteDatabase d){
            d.execSQL("CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT NOT NULL,category TEXT NOT NULL,amount INTEGER NOT NULL,created TEXT NOT NULL)");
            d.execSQL("CREATE TABLE shopping(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT NOT NULL,checked INTEGER NOT NULL DEFAULT 0)");
        }
        @Override public void onUpgrade(SQLiteDatabase d,int old,int next){}
        long monthTotal(){
            String month=new SimpleDateFormat("yyyy-MM",Locale.ROOT).format(new Date())+"-01";
            Cursor c=getReadableDatabase().rawQuery("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE created>=?",new String[]{month});
            try{return c.moveToFirst()?c.getLong(0):0;}finally{c.close();}
        }
        long getLastExpenseId(){
            Cursor c=getReadableDatabase().rawQuery("SELECT COALESCE(MAX(id),0) FROM expenses",null);
            try{return c.moveToFirst()?c.getLong(0):0;}finally{c.close();}
        }
        long getExpenseCount(){
            Cursor c=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM expenses",null);
            try{return c.moveToFirst()?c.getLong(0):0;}finally{c.close();}
        }
    }
}