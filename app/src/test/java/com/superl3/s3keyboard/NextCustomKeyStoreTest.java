package com.superl3.s3keyboard;

import org.junit.Test;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.*;

public final class NextCustomKeyStoreTest {
    private static final String SCOPE = "english/qwerty/normal";
    private static final String ENTER = SCOPE + "/key/cmd-enter/0";
    private static final String FUTURE = SCOPE + "/key/cmd-future_action/4";
    private static final String RESERVED = SCOPE + "/key/cmd-reserved_phrases/0";

    @Test public void emptyAndVersionZeroMigrateWithoutChangingExistingDefaults() {
        assertTrue(NextCustomKeyStore.decode(null).overrides.entries.isEmpty());
        assertTrue(NextCustomKeyStore.decode("{\"schema\":0}").overrides.entries.isEmpty());
        assertTrue(NextCustomKeyStore.decode("{\"schema\":0,\"bindings\":[]}").layouts.isEmpty());
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode("{\"schema\":0,\"bindings\":[{}]}"));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode("{\"schema\":2,\"bindings\":[]}"));
    }

    @Test public void roundTripPreservesDisabledLiteralAndUnavailableIdsWithLayout() {
        Map<String,Map<GestureAction,NextKeyMapping.Binding>> entries = new LinkedHashMap<>();
        entries.put(ENTER, Collections.singletonMap(GestureAction.UP, NextKeyMapping.Binding.DISABLED));
        entries.put(FUTURE, Collections.singletonMap(GestureAction.LONG_PRESS, NextKeyMapping.Binding.value("hi\uD83D\uDE00")));
        NextCustomKeyStore.Document original = new NextCustomKeyStore.Document(
                new NextKeyMapping.Overrides(1,entries),
                Collections.singletonMap(SCOPE,new NextCustomKeyMappingResolver.LayoutRequest(
                        Arrays.asList(FUTURE,ENTER,RESERVED),Collections.singletonList(RESERVED))));
        String json = NextCustomKeyStore.encode(original);
        NextCustomKeyStore.Document restored = NextCustomKeyStore.decode(json);
        assertEquals(NextKeyMapping.Kind.DISABLED,restored.overrides.get(ENTER,GestureAction.UP).kind);
        assertEquals("hi\uD83D\uDE00",restored.overrides.get(FUTURE,GestureAction.LONG_PRESS).value);
        assertEquals(Arrays.asList(FUTURE,ENTER,RESERVED),restored.layouts.get(SCOPE).order);
        assertEquals(Collections.singletonList(RESERVED),restored.layouts.get(SCOPE).hidden);
        assertEquals(json,NextCustomKeyStore.encode(restored));
        assertThrows(UnsupportedOperationException.class, () -> restored.layouts.clear());
    }

    private static String document(String bindings) {
        return "{\"schema\":1,\"bindings\":["+bindings+"],\"layouts\":[]}";
    }
    private static String row(String id, String gestures) {
        return "{\"id\":\""+id+"\",\"gestures\":["+gestures+"]}";
    }

    @Test public void rejectsBadShapeDuplicateEntriesAndBadActions() {
        String disabled = "{\"gesture\":\"UP\",\"kind\":\"DISABLED\"}";
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(document(row(ENTER,disabled)+","+row(ENTER,disabled))));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(document(row(ENTER,disabled+","+disabled))));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(document(row(ENTER,"{\"gesture\":\"SIDEWAYS\",\"kind\":\"DISABLED\"}"))));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(document(row(ENTER,"{\"gesture\":\"UP\",\"kind\":\"VALUE\",\"value\":\"__remote_esc__\"}"))));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(document(row(ENTER,"{\"gesture\":\"UP\",\"kind\":\"VALUE\",\"value\":3}"))));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(document(row("invalid/id",disabled))));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(document(row(ENTER,disabled))+"garbage"));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode("{\"schema\":\"1\",\"bindings\":[],\"layouts\":[]}"));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode("{\"schema\":1,\"bindings\":[],\"layouts\":[],\"extra\":0}"));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode("x".repeat(NextCustomKeyStore.MAX_JSON+1)));
    }

    @Test public void strictImportRejectsDuplicateEscapedKeysLenientSyntaxAndDeepNesting() {
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(
                "{\"schema\":1,\"schema\":0,\"bindings\":[],\"layouts\":[]}"));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(
                "{\"schema\":1,\"\\u0073chema\":0,\"bindings\":[],\"layouts\":[]}"));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(
                "{schema:1,bindings:[],layouts:[]}"));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(
                "{\"schema\":01,\"bindings\":[],\"layouts\":[]}"));
        assertThrows(IllegalArgumentException.class, () -> NextCustomKeyStore.decode(
                "[".repeat(1000)+"]".repeat(1000)));
    }

    @Test public void themeIndependentDocumentChangesDoNotDropUnrelatedIds() {
        NextCustomKeyStore.Document initial = new NextCustomKeyStore.Document(
                new NextKeyMapping.Overrides(1,Collections.singletonMap(FUTURE,
                        Collections.singletonMap(GestureAction.UP, NextKeyMapping.Binding.DISABLED))),
                Collections.emptyMap());
        NextCustomKeyStore.Document second = initial.withLayout(SCOPE,new NextCustomKeyMappingResolver.LayoutRequest(
                Collections.singletonList(ENTER),Collections.emptyList()));
        assertTrue(initial.layouts.isEmpty());
        assertSame(initial.overrides,second.overrides);
        assertEquals(NextKeyMapping.Kind.DISABLED,second.overrides.get(FUTURE,GestureAction.UP).kind);
        assertTrue(second.withLayout(SCOPE,null).layouts.isEmpty());
    }
}
