package com.superl3.s3keyboard;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class NextEmojiCatalogTest {
    static NextEmojiCatalog catalog() throws IOException {
        Path path=Path.of("src/main/assets/newswipe-emoji/catalog.tsv");
        if (!Files.isRegularFile(path)) path=Path.of("app/src/main/assets/newswipe-emoji/catalog.tsv");
        return NextEmojiCatalog.read(Files.newInputStream(path));
    }

    @Test public void exactOfficialSequencesAndKoreanEnglishSearch() throws IOException {
        NextEmojiCatalog c=catalog();
        assertEquals(3781,c.size());
        for (String glyph:List.of("👩🏽‍💻","👨‍👩‍👧‍👦","🇰🇷","❤️","👍🏿","1️⃣"))
            assertTrue(glyph,c.contains(glyph));
        assertFalse(c.contains("not emoji")); assertFalse(c.contains("😀😀")); assertFalse(c.contains("❤"));
        assertTrue(c.search("웃음",null,0).stream().anyMatch(e->e.category==NextEmojiCatalog.Category.SMILEYS));
        assertTrue(c.search("smiling face",null,0).stream().anyMatch(e->e.glyph.equals("😀")));
        assertTrue(c.search("대한민국",NextEmojiCatalog.Category.FLAGS,0).stream().anyMatch(e->e.glyph.equals("🇰🇷"))
                || c.search("한국",NextEmojiCatalog.Category.FLAGS,0).stream().anyMatch(e->e.glyph.equals("🇰🇷")));
        assertTrue(c.search("🇰🇷",null,0).stream().anyMatch(e->e.glyph.equals("🇰🇷")));
    }
    @Test public void pagesBoundedDistinctAndCategoryFilter() throws IOException {
        NextEmojiCatalog c=catalog();
        List<NextEmojiCatalog.Entry> first=c.search("",NextEmojiCatalog.Category.PEOPLE,0);
        List<NextEmojiCatalog.Entry> second=c.search("",NextEmojiCatalog.Category.PEOPLE,1);
        assertEquals(NextEmojiCatalog.MAX_RESULTS,first.size());
        assertEquals(NextEmojiCatalog.MAX_RESULTS,second.size());
        assertTrue(first.stream().noneMatch(second::contains));
        assertTrue(second.stream().allMatch(e->e.category==NextEmojiCatalog.Category.PEOPLE));
        assertTrue(c.search("",null,Integer.MAX_VALUE).isEmpty());
    }
    @Test public void contextualSuggestionsExplicitBounded() throws IOException {
        NextEmojiCatalog c=catalog();
        assertTrue(c.contextSuggestions("pizza").stream().anyMatch(e->e.glyph.equals("🍕")));
        assertTrue(c.contextSuggestions("피자").stream().anyMatch(e->e.glyph.equals("🍕")));
        assertTrue(c.contextSuggestions("x".repeat(513)).isEmpty());
        assertTrue(c.contextSuggestions(" ").isEmpty());
        assertTrue(c.contextSuggestions("food happy party heart travel").size()<=24);
    }
    @Test public void badDataRejectsWholeCatalog() throws IOException {
        for (String value:List.of("bad\n",NextEmojiCatalog.VERSION+"\ninvalid\n",
                NextEmojiCatalog.VERSION+"\nsmileys\t😀\tgrin\t웃음\nsmileys\t😀\tgrin\t웃음\n")) {
            try { NextEmojiCatalog.read(new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8))); fail(value); }
            catch (IOException expected) {}
        }
    }
    @Test public void recentAndFavoriteRecordsBoundedDeduplicatedAllowlisted() throws IOException {
        NextEmojiCatalog c=catalog();
        List<String> list=NextEmojiHistory.decode("😀\ninvalid\n😀\n🇰🇷",c,32);
        assertEquals(List.of("😀","🇰🇷"),list);
        assertEquals(List.of("🇰🇷","😀"),NextEmojiHistory.push(list,"🇰🇷",2));
        assertEquals(List.of("🍕","😀"),NextEmojiHistory.push(list,"🍕",2));
        assertEquals(list,NextEmojiHistory.decode(NextEmojiHistory.encode(list),c,32));
    }
}
