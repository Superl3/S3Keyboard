package com.superl3.s3keyboard;

import android.text.InputType;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import static org.junit.Assert.*;

public final class KoreanCorrectionEngineTest {
    private static File asset(String name) {
        File p=new File("src/main/assets/newswipe-ko",name);
        return p.exists()?p:new File("app/src/main/assets/newswipe-ko",name);
    }
    static List<String> fixtures() throws IOException {
        File p=new File("src/test/resources/newswipe-ko/evaluation.tsv");
        if(!p.exists())p=new File("app/src/test/resources/newswipe-ko/evaluation.tsv");
        return Files.readAllLines(p.toPath(),StandardCharsets.UTF_8);
    }
    static KoreanCorrectionEngine engine(KoreanTypoModel model) {
        return new KoreanCorrectionEngine(()->new FileInputStream(asset("base.s3k.gz")),
                ()->new FileInputStream(asset("known.bin")),()->new FileInputStream(asset("context.s3c.gz")),model);
    }
    static KoreanCorrectionContract.Request request(NextEditorSession s,String text) {
        return new KoreanCorrectionContract.Request(s.snapshot(text,0,text.length(),text.length()),0,text.length());
    }
    private static KoreanCorrectionContract.Result suggest(KoreanCorrectionEngine e,String text) {
        return e.suggest(request(NextEditorSessionTest.normal(),text),NextLearningContract.Snapshot.EMPTY);
    }
    private static String top(KoreanCorrectionContract.Result r) {
        return r.candidates.isEmpty()?"":r.candidates.get(0).replacement;
    }
    @Test public void requiredBrokenAndSpellingFixturesBothLayouts() throws IOException {
        List<String> fixtures=fixtures();
        for(KoreanTypoModel model:new KoreanTypoModel[]{KoreanTypoModel.dingul(),KoreanTypoModel.qwerty()}) {
            try(KoreanCorrectionEngine e=engine(model)) {
                for(String line:fixtures) {
                    if(line.startsWith("#")||line.isEmpty())continue;
                    String[] f=line.split("\t");
                    KoreanCorrectionContract.Result r=suggest(e,f[1]);
                    assertEquals(f[1],r.request.original());
                    if(f[0].equals("required"))assertEquals(f[1],f[2],top(r));
                    if(f[0].equals("preserve"))assertTrue(f[1]+" -> "+top(r),r.candidates.isEmpty());
                    assertTrue(r.candidates.size()<=8);
                }
            }
        }
    }
    @Test public void distanceAndActualFactoryProximity() {
        KoreanTypoModel dingul=KoreanTypoModel.fromRows(KeyboardLayoutFactory.build(
                KeyboardSettings.defaults().withKeyboardMode(KeyboardMode.HANGUL),
                KeyboardSurface.NORMAL,KeyboardLayoutProfiles.defaults()));
        KoreanTypoModel qwerty=KoreanTypoModel.qwerty();
        assertTrue(dingul.substitute('ㄴ','ㄷ')<qwerty.substitute('ㄴ','ㄷ'));
        assertTrue(dingul.substitute('ㅓ','ㅗ')<dingul.substitute('ㅓ','ㅏ'));
        assertTrue(qwerty.substitute('ㅈ','ㄷ')<qwerty.substitute('ㅈ','ㅎ'));
        float[][] scratch=new float[3][121];
        assertEquals(0f,qwerty.distance(KoreanTypoModel.letters("괜"),KoreanTypoModel.letters("고ㅐㄴ"),2,scratch),.001);
        assertEquals(.72f,qwerty.distance(new char[]{'ㄱ','ㅏ'},new char[]{'ㅏ','ㄱ'},2,scratch),.001);
        assertEquals(.65f,qwerty.distance(new char[]{'ㄱ','ㄱ'},new char[]{'ㄱ'},2,scratch),.001);
        assertEquals(.95f,qwerty.distance(new char[]{'ㄱ','ㅏ'},new char[]{'ㄱ'},2,scratch),.001);
    }
    @Test public void staleAndFailureNeverYieldCandidates() {
        NextEditorSession s=NextEditorSessionTest.normal();
        KoreanCorrectionContract.Request r=request(s,"됬다");
        try(KoreanCorrectionEngine e=engine(KoreanTypoModel.dingul())) {
            s.invalidate();assertTrue(e.suggest(r,NextLearningContract.Snapshot.EMPTY).candidates.isEmpty());
        }
        AtomicInteger calls=new AtomicInteger();
        try(KoreanCorrectionEngine e=new KoreanCorrectionEngine(()->{
            calls.incrementAndGet();return new ByteArrayInputStream(new byte[]{1,2,3});},null,KoreanTypoModel.qwerty())) {
            assertTrue(suggest(e,"됬다").candidates.isEmpty());
            assertTrue(suggest(e,"됬다").candidates.isEmpty());
            assertEquals(1,calls.get());
        }
        NextEditorSession privateSession=NextEditorSessionTest.session(
                InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD,0,false,true);
        assertNull(privateSession.snapshot("됬다",0,2,2));
    }
    @Test(timeout=20000) public void asyncLatestOnlyAndExplicitPick() throws Exception {
        CountDownLatch started=new CountDownLatch(1),release=new CountDownLatch(1),done=new CountDownLatch(1);
        AtomicInteger staleCallbacks=new AtomicInteger();
        try(KoreanCorrectionEngine e=new KoreanCorrectionEngine(()->{
            started.countDown();
            try{if(!release.await(10,TimeUnit.SECONDS))throw new IOException("test latch timeout");}catch(InterruptedException interrupted){
                Thread.currentThread().interrupt();throw new IOException(interrupted);
            }
            return new FileInputStream(asset("base.s3k.gz"));
        },null,KoreanTypoModel.dingul())) {
            NextEditorSession s=NextEditorSessionTest.normal();
            e.submit(request(s,"고ㅔㄴ찮아요"),NextLearningContract.Snapshot.EMPTY,(g,r)->staleCallbacks.incrementAndGet());
            assertTrue(started.await(5,TimeUnit.SECONDS));
            s.invalidate();
            NextEditorSession live=NextEditorSessionTest.normal();
            e.submit(request(live,"됬다"),NextLearningContract.Snapshot.EMPTY,(g,r)->{
                if(e.isCurrent(g,r)&&top(r).equals("됐다")&&r.canApplyExplicitPick(live,r.candidates.get(0),"됬다",0,2,2))done.countDown();
            });
            release.countDown();
            assertTrue(done.await(10,TimeUnit.SECONDS));
            assertEquals(0,staleCallbacks.get());
        } finally {release.countDown();}
    }
    @Test public void learningSnapshotPreservesAndBlocks() {
        try(KoreanCorrectionEngine e=engine(KoreanTypoModel.qwerty())) {
            NextLearningContract.Snapshot known=new NextLearningContract.Snapshot(Collections.singletonMap("됬다",3.0),Collections.emptySet());
            assertTrue(e.suggest(request(NextEditorSessionTest.normal(),"됬다"),known).candidates.isEmpty());
            NextLearningContract.Snapshot blocked=new NextLearningContract.Snapshot(Collections.emptyMap(),Collections.singleton("됐다"));
            assertFalse(e.suggest(request(NextEditorSessionTest.normal(),"됬다"),blocked).candidates.stream().anyMatch(c->c.replacement.equals("됐다")));
        }
    }

    @Test public void realContextAndVerifiedOptionalPack() throws Exception {
        KoreanDictionary dictionary=KoreanDictionary.load(new FileInputStream(asset("base.s3k.gz")));
        KoreanContextModel model=KoreanContextModel.load(new FileInputStream(asset("context.s3c.gz")),dictionary);
        assertEquals(50000,dictionary.size());
        assertEquals(30000,model.size());
        assertTrue(model.bonus(dictionary.id("오늘"),dictionary.id("아침"))>.06);
        assertEquals(0,model.bonus(dictionary.id("오늘"),dictionary.id("학교")),0);
        NextEditorSession session=NextEditorSessionTest.normal();
        KoreanCorrectionContract.Request req=new KoreanCorrectionContract.Request(session.snapshot("오늘 아찜",0,5,5),3,5);
        KoreanCandidateRanker ranker=new KoreanCandidateRanker(req,NextLearningContract.Snapshot.EMPTY,dictionary,model);
        ranker.add("학교",.5,KoreanCorrectionContract.Source.TYPO);
        ranker.add("아침",.5,KoreanCorrectionContract.Source.TYPO);
        assertEquals("아침",ranker.finish().get(0).replacement);
        File pack=new File("../tools/newswipe-ko/packs/ko-standard-s3k.zip");
        if(!pack.exists())pack=new File("tools/newswipe-ko/packs/ko-standard-s3k.zip");
        assertTrue(pack.isFile());
        try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(pack)) {
            KoreanDictionary optional=KoreanDictionary.load(zip.getInputStream(zip.getEntry("base.s3k.gz")));
            assertEquals(80000,optional.size());
            assertEquals(60000,KoreanContextModel.load(zip.getInputStream(zip.getEntry("context.s3c.gz")),optional).size());
            assertThrows(IOException.class,()->KoreanContextModel.load(new FileInputStream(asset("context.s3c.gz")),optional));
        }
        try(KoreanCorrectionEngine e=KoreanCorrectionEngine.optionalPack(pack,KoreanTypoModel.dingul())) {
            assertEquals("됐다",top(suggest(e,"됬다")));
            assertEquals("괜찮아요",top(suggest(e,"고ㅔㄴ찮아요")));
        }
        try(KoreanCorrectionEngine e=KoreanCorrectionEngine.optionalPack(new File(pack.getParentFile(),"missing.zip"),KoreanTypoModel.dingul())) {
            assertTrue(suggest(e,"됬다").candidates.isEmpty());
        }
    }
    @Test public void productiveMorphologyAndSeparatedJamo() {
        try(KoreanCorrectionEngine e=engine(KoreanTypoModel.dingul())) {
            assertTrue(suggest(e,"연구했어요").candidates.isEmpty());
            assertEquals("학교는",top(suggest(e,"학교은")));
            assertEquals("학교로",top(suggest(e,"학교으로")));
            assertEquals("감사합니다",top(suggest(e,"ㄱㅏㅁㅅㅏㅎㅏㅂㄴㅣㄷㅏ")));
            assertTrue(suggest(e,"ㅎㅎㅋㅋ").candidates.isEmpty());
            assertTrue(suggest(e,"OpenXR").candidates.isEmpty());
        }
    }
    @Test(timeout=5000) public void closeDoesNotWaitForColdLoader() throws Exception {
        CountDownLatch started=new CountDownLatch(1),release=new CountDownLatch(1);
        AtomicInteger callbacks=new AtomicInteger();
        KoreanCorrectionEngine e=new KoreanCorrectionEngine(()->{
            started.countDown();
            // Simulate a loader which does not stop immediately on interruption.
            try {
                while(!release.await(100,TimeUnit.MILLISECONDS)){}
            }catch(InterruptedException interrupted) {
                try{release.await(3,TimeUnit.SECONDS);}catch(InterruptedException again){Thread.currentThread().interrupt();}
            }
            throw new IOException("closed");
        },null,KoreanTypoModel.qwerty());
        try {
            e.submit(request(NextEditorSessionTest.normal(),"됬다"),NextLearningContract.Snapshot.EMPTY,(g,r)->callbacks.incrementAndGet());
            assertTrue(started.await(2,TimeUnit.SECONDS));
            long t=System.nanoTime();e.close();
            assertTrue("close blocked on IO",System.nanoTime()-t<TimeUnit.SECONDS.toNanos(1));
            assertEquals(0,callbacks.get());
        }finally{release.countDown();e.close();}
    }
}
