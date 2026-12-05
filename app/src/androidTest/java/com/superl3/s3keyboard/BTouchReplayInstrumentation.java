package com.superl3.s3keyboard;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import java.lang.reflect.*;
import java.util.*;
import java.util.function.Consumer;

/** Standalone Android replay of the production View, without an editor or persisted learning. */
public final class BTouchReplayInstrumentation extends Instrumentation {
    private final List<String> outputs = new ArrayList<>();
    private final List<Long> latency = new ArrayList<>();
    private final List<Long> moveLatency = new ArrayList<>();
    private View view;
    private long downTime, eventStart;
    private int scheduled, moves;
    private boolean measuring;

    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            runOnMainSync(() -> {
                try { replay(result); }
                catch (Exception e) { throw new IllegalStateException(e); }
            });
            result.putString("result", "PASS");
            finish(Activity.RESULT_OK, result);
        } catch (Throwable e) {
            result.putString("result", "FAIL: " + android.util.Log.getStackTraceString(e));
            finish(Activity.RESULT_CANCELED, result);
        }
    }
    private void replay(Bundle result) throws Exception {
        Class<?> cls = type("HangulKeyboardView");
        Constructor<?> ctor = cls.getDeclaredConstructor(Context.class, boolean.class);
        ctor.setAccessible(true);
        view = (View) ctor.newInstance(getTargetContext(), true);
        Class<?> settings = type("KeyboardSettings"), mode = type("KeyboardMode");
        Method defaults = settings.getDeclaredMethod("defaults");
        defaults.setAccessible(true);
        Object base = defaults.invoke(null);
        Field en = mode.getDeclaredField("ENGLISH"), ko = mode.getDeclaredField("HANGUL");
        en.setAccessible(true); ko.setAccessible(true);
        Object english = call(base, "withKeyboardMode", new Class<?>[]{mode}, en.get(null));
        Object hangul = call(base, "withKeyboardMode", new Class<?>[]{mode}, ko.get(null));
        english = call(english, "withHintVisibility", new Class<?>[]{boolean.class,boolean.class,boolean.class}, true,true,true);
        setMode(english);
        call(view, "setOnKeyGestureListener", new Class<?>[]{Consumer.class}, (Consumer<String>) value -> {
            if (measuring) latency.add(System.nanoTime() - eventStart);
            outputs.add(value);
        });
        view.layout(0, 0, 1080, 600);
        RectF q = key("q"), p = key("p");
        tap(q); exact("q");
        down(q); pointerDown(q,p); pointerUp(q,p); exact(); up(q); exact("q","p");
        down(q); pointerDown(q,p); event(MotionEvent.ACTION_CANCEL,q,p); exact();
        tap(q); tap(q); exact("q","q");
        RectF slide = new RectF(q); slide.offset(0,-250);
        down(q); event(MotionEvent.ACTION_MOVE,slide); event(MotionEvent.ACTION_MOVE,q); up(q);
        exact((String) field(field(slot("q"),"key"),"upSlide"));
        RectF shift = key("Shift");
        down(shift); pointerDown(shift,p); pointerUp(shift,p); up(shift);
        exact((String) field(field(slot("Shift"),"key"),"tap"),"p");
        down(q); setMode(hangul); up(q); exact(); setMode(english);
        q = key("q"); p = key("p");
        for (int i=0; i<100; i++) {
            down(q); pointerDown(q,p);
            if(i%3==0) {
                pointerUp(q,p); exact(); up(q); exact("q","p");
            } else if(i%3==1) {
                event(MotionEvent.ACTION_POINTER_UP,q,p);
                eventIds(MotionEvent.ACTION_UP,new int[]{1},p); exact("q","p");
            } else {
                pointerUp(q,p); event(MotionEvent.ACTION_CANCEL,q); exact();
            }
        }
        RectF del = key("Del");
        String deleteValue = (String)field(field(slot("Del"),"key"),"tap");
        for(int i=0;i<100;i++) {
            down(del); runTouchCallback("longPressRunnable");
            Runnable repeat = (Runnable)field(view,"repeatController");
            view.removeCallbacks(repeat); repeat.run();
            up(del); exact(deleteValue,deleteValue);
            view.removeCallbacks(repeat); repeat.run(); exact();
        }
        setMode(hangul);
        Object first = null, second = null;
        for(Object candidate:(List<?>)field(view,"keySlots")) {
            if((Boolean)field(candidate,"dingulMainKey")) {
                if(first==null) first=candidate; else {second=candidate;break;}
            }
        }
        if(first==null||second==null) throw new AssertionError("Dingul fixture");
        RectF firstKey = new RectF((RectF)call(first,"visualBounds",new Class<?>[0]));
        RectF secondKey = new RectF((RectF)call(second,"visualBounds",new Class<?>[0]));
        String firstTap=(String)field(field(first,"key"),"tap");
        String secondTap=(String)field(field(second,"key"),"tap");
        setField(view,"singleTapCommitModeEnabled",true);
        for(int i=0;i<100;i++) {
            down(firstKey); runTouchCallback("singleInputHoldCommitRunnable"); exact(firstTap);
            event(MotionEvent.ACTION_MOVE,secondKey);
            runTouchCallback("singleInputCandidateSelectRunnable");
            runTouchCallback("singleInputHoldCommitRunnable"); exact(secondTap);
            event(MotionEvent.ACTION_MOVE,firstKey);
            runTouchCallback("singleInputCandidateSelectRunnable");
            runTouchCallback("singleInputHoldCommitRunnable"); exact(firstTap);
            up(firstKey); exact();
        }
        setMode(english);
        q = key("q"); p = key("p");
        result.putString("ordering", "tap/slide/shift/mode + 100 overlap/cancel + 100 repeat + 100 Dingul continuation/reentry PASS");
        // Detached preview-only view; real gesture resolution and listener boundary, no IME.
        for(int i=0;i<200;i++) jitterTap(i%2==0?q:p);
        outputs.clear(); scheduled=0; moves=0;
        long bytesBefore=stat("art.gc.bytes-allocated"), gcBefore=stat("art.gc.gc-count");
        measuring=true;
        for(int batch=0;batch<3;batch++) {
            int startIndex=outputs.size();
            for(int i=0;i<500;i++) jitterTap(i%2==0?q:p);
            if(outputs.size()-startIndex!=500) throw new AssertionError("batch count");
            for(int i=0;i<500;i++) if(!outputs.get(startIndex+i).equals(i%2==0?"q":"p"))
                throw new AssertionError("batch order");
        }
        measuring=false;
        reportDelta(result,"typing_allocated_bytes",bytesBefore,stat("art.gc.bytes-allocated"));
        reportDelta(result,"typing_gc_count",gcBefore,stat("art.gc.gc-count"));
        result.putInt("commits",outputs.size()); result.putInt("moves",moves);
        result.putInt("move_preview_schedules",scheduled);
        long[] ns=new long[latency.size()];
        for(int i=0;i<ns.length;i++) ns[i]=latency.get(i);
        percentiles(result,"up_listener",ns);
        long[] moveNs=new long[moveLatency.size()];
        for(int i=0;i<moveNs.length;i++)moveNs[i]=moveLatency.get(i);
        percentiles(result,"move_dispatch",moveNs);
        Bitmap bitmap=Bitmap.createBitmap(1080,600,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(bitmap);
        for(int i=0;i<10;i++) view.draw(canvas);
        long[] draw=new long[100];
        for(int i=0;i<draw.length;i++) { long start=System.nanoTime(); view.draw(canvas); draw[i]=System.nanoTime()-start; }
        percentiles(result,"software_draw",draw);
        down(q);
        for(int i=0;i<10;i++) view.draw(canvas);
        bytesBefore=stat("art.gc.bytes-allocated"); gcBefore=stat("art.gc.gc-count");
        for(int i=0;i<draw.length;i++){long start=System.nanoTime();view.draw(canvas);draw[i]=System.nanoTime()-start;}
        reportDelta(result,"pressed_draw_allocated_bytes",bytesBefore,stat("art.gc.bytes-allocated"));
        reportDelta(result,"pressed_draw_gc_count",gcBefore,stat("art.gc.gc-count"));
        percentiles(result,"pressed_software_draw",draw);
        int[] pixels = new int[1080*600]; bitmap.getPixels(pixels,0,1080,0,0,1080,600);
        result.putString("pressed_pixel_hash",Integer.toHexString(Arrays.hashCode(pixels)));
        up(q); outputs.clear();
        bitmap.recycle();
        verifyCandidateTrace(result,q,p);
    }
    private void verifyCandidateTrace(Bundle result,RectF q,RectF p) throws Exception {
        try { view.getClass().getDeclaredMethod("setNextInputTrace",type("NextInputTrace")); }
        catch(NoSuchMethodException n0){result.putString("trace","N0 not wired");return;}
        Class<?> traceType=type("NextInputTrace"), sessionType=type("NextEditorSession"), policyType=type("NextEditorSession$Policy");
        Class<?> editorPolicyType=type("EditorInputPolicy");
        Method policyFrom=policyType.getDeclaredMethod("from",editorPolicyType,int.class,int.class,boolean.class,boolean.class);
        policyFrom.setAccessible(true);
        Method editorFrom=editorPolicyType.getDeclaredMethod("fromEditorInfo",int.class,int.class);
        editorFrom.setAccessible(true);
        Object editorPolicy=editorFrom.invoke(null,android.text.InputType.TYPE_CLASS_TEXT,0);
        Object policy=policyFrom.invoke(null,editorPolicy,android.text.InputType.TYPE_CLASS_TEXT,0,false,true);
        Constructor<?> sessionCtor=sessionType.getDeclaredConstructor(policyType);sessionCtor.setAccessible(true);
        Object session=sessionCtor.newInstance(policy);
        Constructor<?> traceCtor=traceType.getDeclaredConstructor();traceCtor.setAccessible(true);
        Object trace=traceCtor.newInstance();
        call(trace,"start",new Class<?>[]{sessionType,boolean.class},session,true);
        call(view,"setNextInputTrace",new Class<?>[]{traceType},trace);
        down(q);pointerDown(q,p);pointerUp(q,p);up(q);exact("q","p");
        Bitmap bitmap=Bitmap.createBitmap(1080,600,Bitmap.Config.ARGB_8888);
        view.draw(new Canvas(bitmap));bitmap.recycle();
        List<?> events=(List<?>)call(trace,"snapshot",new Class<?>[0]);
        List<Integer> dispatchOrder=new ArrayList<>();
        int draws=0;
        for(Object ev:events){
            String stage=String.valueOf(field(ev,"stage"));
            if(stage.equals("DISPATCH_START"))dispatchOrder.add((Integer)field(ev,"pointerId"));
            if(stage.equals("DRAW_COMPLETED"))draws++;
            if(stage.startsWith("EDITOR_"))throw new AssertionError("view fabricated editor outcome");
        }
        if(!dispatchOrder.equals(Arrays.asList(0,1))||draws!=2)throw new AssertionError("trace ordering/draw count: "+dispatchOrder.size()+"/"+draws);
        down(q);pointerDown(q,p);pointerUp(q,p);event(MotionEvent.ACTION_CANCEL,q);exact();
        events=(List<?>)call(trace,"snapshot",new Class<?>[0]);
        int cancelled=0;
        for(Object ev:events)if(String.valueOf(field(ev,"stage")).equals("CANCELLED"))cancelled++;
        if(cancelled!=2)throw new AssertionError("cancel trace count");
        call(view,"setNextInputTrace",new Class<?>[]{traceType},(Object)null);
        call(trace,"stop",new Class<?>[0]);
        result.putString("trace","real View sequence/draw correlation/cancel PASS; editor stages absent");
        // Candidate-only correctness regressions: geometry replacement and transfer of
        // repeat ownership must not emit stale or duplicate UP output.
        down(q);view.layout(0,0,1000,600);up(q);exact();
        view.layout(0,0,1080,600);q=key("q");p=key("p");
        RectF qUp=new RectF(q), pUp=new RectF(p);qUp.offset(0,-250);pUp.offset(0,-250);
        String qSlide=(String)field(field(slot("q"),"key"),"upSlide");
        String pSlide=(String)field(field(slot("p"),"key"),"upSlide");
        down(q);event(MotionEvent.ACTION_MOVE,qUp);
        Runnable repeat=(Runnable)field(view,"repeatController");
        view.removeCallbacks(repeat);repeat.run();exact(qSlide);
        pointerDown(qUp,p);event(MotionEvent.ACTION_MOVE,qUp,pUp);
        view.removeCallbacks(repeat);repeat.run();exact(pSlide);
        event(MotionEvent.ACTION_POINTER_UP,qUp,pUp);
        eventIds(MotionEvent.ACTION_UP,new int[]{1},pUp);exact();
        view.removeCallbacks(repeat);repeat.run();exact();
        result.putString("candidate_regressions","geometry cancellation and overlapping repeat-owner transfer PASS");
    }
    private void runTouchCallback(String name) throws Exception {
        Object state=((List<?>)field(view,"activeTouches")).get(0);
        Runnable callback=(Runnable)field(state,name);
        if(callback==null)throw new AssertionError("missing timer: "+name);
        view.removeCallbacks(callback);callback.run();
    }
    private static long stat(String key){
        String value=android.os.Debug.getRuntimeStat(key);
        return value==null?-1:Long.parseLong(value);
    }
    private static void reportDelta(Bundle result,String name,long before,long after){
        if(before>=0&&after>=before)result.putLong(name,after-before);
    }
    private static void setField(Object o,String name,Object value) throws Exception {
        Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.set(o,value);
    }
    private static void percentiles(Bundle b,String name,long[] values) {
        Arrays.sort(values);
        b.putLong(name+"_p50_ns",values[(int)Math.ceil(values.length*.50)-1]);
        b.putLong(name+"_p95_ns",values[(int)Math.ceil(values.length*.95)-1]);
        b.putLong(name+"_p99_ns",values[(int)Math.ceil(values.length*.99)-1]);
    }
    private void down(RectF k) throws Exception {event(MotionEvent.ACTION_DOWN,k);}
    private void up(RectF k) throws Exception {event(MotionEvent.ACTION_UP,k);}
    private void tap(RectF k) throws Exception {down(k);up(k);}
    private void pointerDown(RectF a,RectF b) throws Exception {event(MotionEvent.ACTION_POINTER_DOWN|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),a,b);}
    private void pointerUp(RectF a,RectF b) throws Exception {event(MotionEvent.ACTION_POINTER_UP|(1<<MotionEvent.ACTION_POINTER_INDEX_SHIFT),a,b);}
    private void jitterTap(RectF k) throws Exception {
        down(k);
        for(int i=0;i<4;i++) {RectF j=new RectF(k);j.offset(i%2==0?1:-1,1);event(MotionEvent.ACTION_MOVE,j);}
        up(k);
    }
    private void exact(String... expected) {
        if(!outputs.equals(Arrays.asList(expected))) throw new AssertionError("sequence mismatch: expected "+expected.length+", got "+outputs.size());
        outputs.clear();
    }
    private void event(int action,RectF... keys) throws Exception {
        int[] ids=new int[keys.length];for(int i=0;i<ids.length;i++)ids[i]=i;
        eventIds(action,ids,keys);
    }
    private void eventIds(int action,int[] ids,RectF... keys) throws Exception {
        int masked=action&MotionEvent.ACTION_MASK; long now=SystemClock.uptimeMillis();
        if(masked==MotionEvent.ACTION_DOWN) downTime=now;
        MotionEvent.PointerProperties[] props=new MotionEvent.PointerProperties[keys.length];
        MotionEvent.PointerCoords[] coords=new MotionEvent.PointerCoords[keys.length];
        for(int i=0;i<keys.length;i++){
            props[i]=new MotionEvent.PointerProperties();props[i].id=ids[i];props[i].toolType=MotionEvent.TOOL_TYPE_FINGER;
            coords[i]=new MotionEvent.PointerCoords();coords[i].x=keys[i].centerX();coords[i].y=keys[i].centerY();
            coords[i].pressure=1f;coords[i].size=.1f;
        }
        MotionEvent e=MotionEvent.obtain(downTime,now,action,keys.length,props,coords,0,0,1f,1f,0,0,InputDevice.SOURCE_TOUCHSCREEN,0);
        eventStart=System.nanoTime();
        try{view.onTouchEvent(e);}finally{e.recycle();}
        long elapsed=System.nanoTime()-eventStart;
        if(masked==MotionEvent.ACTION_MOVE){
            if(measuring){moves++;moveLatency.add(elapsed);}
            // Detached view has no vsync; drain the actual queued preview callback per MOVE.
            if((Boolean)field(view,"previewPopupUpdateScheduled")){
                if(measuring)scheduled++;
                Runnable cb=(Runnable)field(view,"previewPopupUpdateRunnable");
                view.removeCallbacks(cb);cb.run();
            }
        }
    }
    private void setMode(Object s) throws Exception {call(view,"setSettings",new Class<?>[]{type("KeyboardSettings")},s);}
    private RectF key(String label) throws Exception {return new RectF((RectF)call(slot(label),"visualBounds",new Class<?>[0]));}
    private Object slot(String label) throws Exception {
        for(Object s:(List<?>)field(view,"keySlots")) if(label.equals(field(field(s,"key"),"label")))return s;
        throw new AssertionError("fixture key unavailable");
    }
    private Class<?> type(String name) throws Exception {return Class.forName("com.superl3.s3keyboard."+name,true,getTargetContext().getClassLoader());}
    private static Object field(Object o,String name) throws Exception {Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    private static Object call(Object o,String name,Class<?>[] types,Object... args) throws Exception {
        Method m=o.getClass().getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(o,args);
    }
}
