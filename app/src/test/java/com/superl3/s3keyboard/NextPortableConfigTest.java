package com.superl3.s3keyboard;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public final class NextPortableConfigTest {
    @Test public void roundTripAndLegacySectionAbsent() throws Exception {
        NextPortableConfig empty=NextPortableConfig.empty();
        NextPortableConfig result=NextPortableConfig.decode(empty.encode());
        assertEquals(empty.mappings,result.mappings); assertEquals(empty.screens,result.screens);
        JSONObject sections=new JSONObject();
        assertFalse(BackupRestoreManager.preview(BackupRestoreCodec.encode("test","",sections)).hasNextLayout);
        sections.put(BackupRestoreCodec.SECTION_NEXT_LAYOUT,empty.encode());
        assertTrue(BackupRestoreManager.preview(BackupRestoreCodec.encode("test","",sections)).hasNextLayout);
        assertEquals(2,empty.encode().length());
    }
    @Test public void invalidAndUnexpectedFieldsAreRejected() throws Exception {
        JSONObject object=NextPortableConfig.empty().encode();
        object.put(NextPortableConfig.KEYS,"{broken");
        try { NextPortableConfig.decode(object); fail(); } catch (IllegalArgumentException expected) {}
        object=NextPortableConfig.empty().encode().put("learningConsent",true);
        try { NextPortableConfig.decode(object); fail(); } catch (IllegalArgumentException expected) {}
    }
}
