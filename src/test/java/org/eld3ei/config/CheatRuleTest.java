package org.eld3ei.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CheatRuleTest {

    @Test
    void parsesUrlAction() {
        CheatRule rule = CheatRule.parse("gpt", "url:https://chatgpt.com/");
        assertEquals(CheatRule.ActionType.URL, rule.type());
        assertEquals("https://chatgpt.com/", rule.payload());
        assertEquals("url:https://chatgpt.com/", rule.storedValue());
    }

    @Test
    void parsesFunctionAction() {
        CheatRule rule = CheatRule.parse("ccadt", "func:addCheat");
        assertEquals(CheatRule.ActionType.FUNCTION, rule.type());
        assertEquals("addCheat", rule.payload());
        assertEquals("func:addCheat", rule.storedValue());
    }

    @Test
    void parsesCommandAndFileActions() {
        assertEquals(CheatRule.ActionType.CMD, CheatRule.parse("note", "CMD:start notepad").type());
        assertEquals(CheatRule.ActionType.FILE, CheatRule.parse("doc", "file:D:/demo.docx").type());
        assertEquals("D:/demo.docx", CheatRule.parse("doc", "file:D:/demo.docx").payload());
    }

    @Test
    void keepsTextActionsLiteral() {
        CheatRule plain = CheatRule.parse("mail", "eld3ei@gmail.com");
        assertEquals(CheatRule.ActionType.TEXT, plain.type());
        assertEquals("eld3ei@gmail.com", plain.storedValue());

        CheatRule forced = CheatRule.parse("raw", "TEXT:CMD:not-a-command");
        assertEquals(CheatRule.ActionType.TEXT, forced.type());
        assertEquals("CMD:not-a-command", forced.payload());
    }

    @Test
    void prefixIsCaseInsensitive() {
        assertEquals(CheatRule.ActionType.URL, CheatRule.parse("a", "Url:https://example.com").type());
        assertEquals(CheatRule.ActionType.FUNCTION, CheatRule.parse("b", "Func:addCheat").type());
    }
}
