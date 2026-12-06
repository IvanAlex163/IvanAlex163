package com.finmate.personal;

import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline shopping-list text parser. Uses explicit separators first, then a
 * dictionary of common product stems. Always show editable preview to user.
 */
public final class ShoppingParser {
    private ShoppingParser() {}

    private static final String STEMS =
        "молок|хлеб|батон|булк|яйц|яиц|картоф|картош|морков|лук|чеснок|"
      + "помидор|томат|огурц|капуст|свекл|перец|кабач|баклажан|"
      + "яблок|банан|груш|апельсин|мандарин|лимон|виноград|клубник|"
      + "арбуз|дын|персик|авокад|"
      + "сыр|творог|сметан|кефир|йогурт|сливк|масл|"
      + "колбас|сосиск|ветчин|мяс|говядин|свинин|куриц|курин|индейк|фарш|рыб|"
      + "рис(?:а|у|ом)?|греч|макарон|вермишел|круп|овсян|мук|"
      + "сахар|сол[ьи]|кофе|чай|какао|печень|конфет|шоколад|морожен|"
      + "сок|вод[а-я]*|лимонад|газировк|"
      + "майонез|кетчуп|соус|горчиц|уксус|маслин|оливк|"
      + "хлопь|мюсли|пельмен|вареник|пицц|"
      + "порошок|шампун|мыл|гель|паст|щетк|салфетк|бумаг|"
      + "памперс|подгузник|крем|дезодорант|"
      + "пакет|губк|тряпк|тряпочк|спичк|батарейк|лампочк|"
      + "ручк|карандаш|тетрад|альбом|скотч|клей|ножниц|"
      + "корм|лекарств|витамин|хозяйственн|посуд|фильтр|";

    private static final int UNICODE_IGNORE_CASE = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    // Match common nouns in multiple grammatical forms.
    private static final Pattern PRODUCT =
        Pattern.compile("(?i)\\b(?:" + STEMS.substring(0, STEMS.length()-1) + ")\\p{L}*\\b", UNICODE_IGNORE_CASE);

    private static final Pattern EXPLICIT =
        Pattern.compile("(?i)\\s*(?:[,;\\n]+|\\b(?:следующее|следующий|дальше|далее|потом|затем)\\b|\\b(?:и\\s+ещё|а\\s+ещё|и\\s+еще|а\\s+еще)\\b)\\s*", UNICODE_IGNORE_CASE);

    private static final Pattern LEADING_DESCRIPTOR = Pattern.compile(
        "(?i)(?:^|\\s)(?:зубн|туалетн|стиральн|бумажн|влажн|сливочн|растительн|минеральн|курин|детск|жидк|питьев|свеж|тверд|твёрд|зелён|зелен|замороженн)\\p{L}*\\s+$", UNICODE_IGNORE_CASE
    );

    private static final Pattern LEADING_QUANTITY = Pattern.compile(
        "(?i)(?:^|\\s)(?:и\\s+)?(?:\\d+|один|одну|одна|два|две|три|четыре|пять|шесть|семь|восемь|девять|десять|полтора|полторы)\\s+$", UNICODE_IGNORE_CASE
    );

    public static ArrayList<String> parse(String raw) {
        ArrayList<String> result=new ArrayList<>();
        if(raw==null)return result;
        String cleaned=raw.trim()
            .replaceAll("(?i)^(?:пожалуйста\\s+)?(?:добавь(?:те)?\\s+(?:мне\\s+)?(?:в\\s+список\\s+)?|нужно\\s+купить\\s+|надо\\s+купить\\s+|купи(?:те)?\\s+|в\\s+список\\s+)(?:купить\\s+)?", "")
            .trim();
        if(cleaned.isEmpty())return result;
        for(String chunk:EXPLICIT.split(cleaned)){
            parseChunk(chunk.trim(),result);
        }
        return result;
    }

    private static void parseChunk(String chunk,ArrayList<String> result){
        if(chunk.isEmpty())return;
        Matcher m=PRODUCT.matcher(chunk);
        ArrayList<Integer> positions=new ArrayList<>();
        while(m.find())positions.add(m.start());
        if(positions.size()<=1){add(result,chunk);return;}
        int start=0;
        for(int i=1;i<positions.size();i++){
            int stop=positions.get(i);
            String before=chunk.substring(start,stop);
            Matcher quantity=LEADING_QUANTITY.matcher(before);
            if(quantity.find() && quantity.start()>0) {
                stop=start+quantity.start()+(before.charAt(quantity.start())==' '?1:0);
            } else {
                Matcher descriptor=LEADING_DESCRIPTOR.matcher(before);
                if(descriptor.find() && descriptor.start()>0)
                    stop=start+descriptor.start()+(before.charAt(descriptor.start())==' '?1:0);
            }
            add(result,chunk.substring(start,stop));
            start=stop;
        }
        add(result,chunk.substring(start));
    }

    private static void add(ArrayList<String> values,String raw){
        String x=raw.trim().replaceAll("(?i)^(?:и|а|ещё|еще)\\s+","")
            .replaceAll("(?i)\\s+(?:и|а)\\s*$","").trim();
        if(!x.isEmpty())values.add(x);
    }
}
