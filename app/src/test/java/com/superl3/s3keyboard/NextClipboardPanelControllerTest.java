package com.superl3.s3keyboard;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class NextClipboardPanelControllerTest {
    @Test public void pinnedItemsFirstAndSearchPreservesRecords() {
        TextToolsStore.Item a=new TextToolsStore.Item("a","Meeting","회의 링크",false,100);
        TextToolsStore.Item b=new TextToolsStore.Item("b","Work","meeting 자료",true,10);
        TextToolsStore.Item c=new TextToolsStore.Item("c","Home","장보기",true,20);
        List<TextToolsStore.Item> source=List.of(a,b,c);
        assertEquals(List.of(c,b,a),NextClipboardPanelController.filterSaved(source,"",false));
        assertEquals(List.of(c,b),NextClipboardPanelController.filterSaved(source,"",true));
        assertEquals(List.of(b,a),NextClipboardPanelController.filterSaved(source,"MEETING",false));
        assertEquals(List.of(a),NextClipboardPanelController.filterSaved(source,"회의 링크",false));
        assertEquals(List.of(a,b,c),source);
    }
    @Test public void whitespaceNormalizationAndMultipleWords() {
        assertTrue(NextClipboardPanelController.matches("  ＡＢＣ  123 ","ABC","abc 123"));
        assertFalse(NextClipboardPanelController.matches("ABC missing","ABC","123"));
        assertTrue(NextClipboardPanelController.matches("","", ""));
    }
}
