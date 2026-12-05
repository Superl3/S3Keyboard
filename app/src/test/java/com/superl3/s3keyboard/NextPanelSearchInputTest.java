package com.superl3.s3keyboard;

import org.junit.Test;
import static org.junit.Assert.*;

public class NextPanelSearchInputTest {
    @Test public void localHangulCompositionAndLatinNumbers() {
        NextPanelSearchInput.Query query=new NextPanelSearchInput.Query();
        for(char ch:"ㅎㅏㄴㄱㅡㄹ".toCharArray()) assertTrue(query.append(ch));
        assertEquals("한글",query.value());
        query.backspace();
        assertEquals("한그",query.value());
        query.append('ㄹ'); query.append(' ');
        for(char ch:"pizza 123".toCharArray()) assertTrue(query.append(ch));
        assertEquals("한글 pizza 123",query.value());
        query.clear();
        assertEquals("",query.value());
    }
    @Test public void boundAndInvalidUtf16() {
        NextPanelSearchInput.Query query=new NextPanelSearchInput.Query();
        for(int i=0;i<64;i++) assertTrue(query.append('a'));
        assertFalse(query.append('b')); assertEquals(64,query.value().length());
        query.clear(); assertFalse(query.append('\ud800')); assertFalse(query.append('\n'));
        assertEquals("",query.value());
    }
}
