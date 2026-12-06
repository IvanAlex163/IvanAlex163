package com.finmate.personal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Color;
import android.view.View;
import java.util.ArrayList;

public final class DonutChartView extends View {
    private static final int[] COLORS={
        Color.rgb(53,220,157),Color.rgb(46,160,246),Color.rgb(255,178,55),
        Color.rgb(175,91,242),Color.rgb(242,91,136),Color.rgb(111,144,244),
        Color.rgb(142,157,184),Color.rgb(0,193,222),Color.rgb(237,120,71),
        Color.rgb(166,203,87)
    };
    private final ArrayList<Long> values;
    private final String totalLabel;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    public DonutChartView(Context ctx,ArrayList<Long> amounts,String total){
        super(ctx);
        values=new ArrayList<>(amounts);
        totalLabel=total;
        setLayerType(View.LAYER_TYPE_SOFTWARE,null);
    }
    public static int color(int n){return COLORS[n%COLORS.length];}
    private float dp(float x){return x*getResources().getDisplayMetrics().density;}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float cx=getWidth()/2f,cy=getHeight()/2f;
        float radius=Math.min(getWidth(),getHeight())*0.32f;
        float thick=dp(28);
        RectF oval=new RectF(cx-radius,cy-radius,cx+radius,cy+radius);
        p.reset();p.setAntiAlias(true);p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(thick);p.setStrokeCap(Paint.Cap.BUTT);
        p.setColor(Color.rgb(45,56,76));
        canvas.drawArc(oval,0,360,false,p);
        long total=0;for(long v:values)if(v>0)total+=v;
        if(total>0){
            float start=-90f;
            for(int i=0;i<values.size();i++){
                float sweep=360f*values.get(i)/(float)total;
                if(sweep<=0)continue;
                p.setColor(color(i));
                canvas.drawArc(oval,start+0.8f,Math.max(0f,sweep-1.6f),false,p);
                start+=sweep;
            }
        }
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(Color.rgb(153,170,189));
        p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        p.setTextSize(dp(12));
        canvas.drawText("РАСХОДЫ",cx,cy-dp(10),p);
        p.setTextSize(dp(18));p.setColor(Color.WHITE);
        float width=p.measureText(totalLabel);
        if(width>radius*1.55f && width>0)p.setTextSize(dp(18)*(radius*1.55f/width));
        canvas.drawText(totalLabel,cx,cy+dp(17),p);
    }
}