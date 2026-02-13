
package org.opencms.json;

import junit.framework.TestCase;

public class TestJSONTokener extends TestCase {

    public void testDehexchar() {

        assertEquals(0, JSONTokener.dehexchar('0'));
        assertEquals(9, JSONTokener.dehexchar('9'));
        assertEquals(10, JSONTokener.dehexchar('A'));
        assertEquals(15, JSONTokener.dehexchar('F'));
        assertEquals(10, JSONTokener.dehexchar('a'));
        assertEquals(15, JSONTokener.dehexchar('f'));
        assertEquals(-1, JSONTokener.dehexchar('G'));
        assertEquals(-1, JSONTokener.dehexchar('z'));
        assertEquals(-1, JSONTokener.dehexchar(' '));
    }

    public void testNext() throws JSONException {

        JSONTokener t = new JSONTokener("abc");
        assertEquals('a', t.next());
        assertEquals('b', t.next());
        assertEquals('c', t.next());
        assertEquals(0, t.next());
    }

    public void testNextExpected() throws JSONException {

        JSONTokener t = new JSONTokener("abc");
        assertEquals('a', t.next('a'));
        assertEquals('b', t.next('b'));
    }

    public void testNextExpectedFails() throws JSONException {

        JSONTokener t = new JSONTokener("abc");
        try {
            t.next('x');
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testNextN() throws JSONException {

        JSONTokener t = new JSONTokener("abcdef");
        assertEquals("abc", t.next(3));
        assertEquals("def", t.next(3));
    }

    public void testNextNZero() throws JSONException {

        JSONTokener t = new JSONTokener("abc");
        assertEquals("", t.next(0));
    }

    public void testNextNBeyondEnd() throws JSONException {

        JSONTokener t = new JSONTokener("ab");
        try {
            t.next(5);
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testBack() throws JSONException {

        JSONTokener t = new JSONTokener("abc");
        t.next();
        t.back();
        assertEquals('a', t.next());
    }

    public void testBackTwiceFails() throws JSONException {

        JSONTokener t = new JSONTokener("abc");
        t.next();
        t.back();
        try {
            t.back();
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testMore() throws JSONException {

        JSONTokener t = new JSONTokener("a");
        assertTrue(t.more());
        t.next();
        assertFalse(t.more());
    }

    public void testNextCleanSkipsWhitespace() throws JSONException {

        JSONTokener t = new JSONTokener("   a");
        assertEquals('a', t.nextClean());
    }

    public void testNextCleanSkipsSlashSlashComment() throws JSONException {

        JSONTokener t = new JSONTokener("// comment\na");
        assertEquals('a', t.nextClean());
    }

    public void testNextCleanSkipsSlashStarComment() throws JSONException {

        JSONTokener t = new JSONTokener("/* comment */a");
        assertEquals('a', t.nextClean());
    }

    public void testNextCleanSkipsHashComment() throws JSONException {

        JSONTokener t = new JSONTokener("# comment\na");
        assertEquals('a', t.nextClean());
    }

    public void testNextCleanUnclosedComment() {

        JSONTokener t = new JSONTokener("/* unclosed");
        try {
            t.nextClean();
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testNextString() throws JSONException {

        JSONTokener t = new JSONTokener("\"hello\"rest");
        t.next();
        assertEquals("hello", t.nextString('"'));
    }

    public void testNextStringWithEscapes() throws JSONException {

        JSONTokener t = new JSONTokener("\"line\\nbreak\"");
        t.next();
        assertEquals("line\nbreak", t.nextString('"'));
    }

    public void testNextStringWithTabEscape() throws JSONException {

        JSONTokener t = new JSONTokener("\"tab\\there\"");
        t.next();
        assertEquals("tab\there", t.nextString('"'));
    }

    public void testNextStringUnterminated() throws JSONException {

        JSONTokener t = new JSONTokener("\"unterminated");
        t.next();
        try {
            t.nextString('"');
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testNextTo() throws JSONException {

        JSONTokener t = new JSONTokener("hello:world");
        assertEquals("hello", t.nextTo(':'));
    }

    public void testNextToDelimiters() throws JSONException {

        JSONTokener t = new JSONTokener("hello,world");
        assertEquals("hello", t.nextTo(",;"));
    }

    public void testNextValue() throws JSONException {

        JSONTokener t = new JSONTokener("\"hello\"");
        assertEquals("hello", t.nextValue());
    }

    public void testNextValueNumber() throws JSONException {

        JSONTokener t = new JSONTokener("42");
        Object val = t.nextValue();
        assertTrue(val instanceof Integer);
        assertEquals(Integer.valueOf(42), val);
    }

    public void testNextValueBoolean() throws JSONException {

        JSONTokener t = new JSONTokener("true");
        assertEquals(Boolean.TRUE, t.nextValue());

        t = new JSONTokener("false");
        assertEquals(Boolean.FALSE, t.nextValue());
    }

    public void testNextValueNull() throws JSONException {

        JSONTokener t = new JSONTokener("null");
        assertEquals(JSONObject.NULL, t.nextValue());
    }

    public void testNextValueObject() throws JSONException {

        JSONTokener t = new JSONTokener("{\"key\":\"value\"}");
        Object val = t.nextValue();
        assertTrue(val instanceof JSONObject);
    }

    public void testNextValueArray() throws JSONException {

        JSONTokener t = new JSONTokener("[1,2,3]");
        Object val = t.nextValue();
        assertTrue(val instanceof JSONArray);
    }

    public void testNextValueDouble() throws JSONException {

        JSONTokener t = new JSONTokener("3.14");
        Object val = t.nextValue();
        assertTrue(val instanceof Double);
    }

    public void testNextValueLong() throws JSONException {

        JSONTokener t = new JSONTokener("999999999999");
        Object val = t.nextValue();
        assertTrue(val instanceof Long);
    }

    public void testNextValueHex() throws JSONException {

        JSONTokener t = new JSONTokener("0xFF");
        Object val = t.nextValue();
        assertTrue(val instanceof Integer);
        assertEquals(Integer.valueOf(255), val);
    }

    public void testSkipTo() throws JSONException {

        JSONTokener t = new JSONTokener("hello world");
        char c = t.skipTo('w');
        assertEquals('w', c);
    }

    public void testSkipToNotFound() throws JSONException {

        JSONTokener t = new JSONTokener("hello");
        char c = t.skipTo('z');
        assertEquals(0, c);
    }

    public void testSyntaxError() {

        JSONTokener t = new JSONTokener("test");
        JSONException e = t.syntaxError("test error");
        assertNotNull(e);
        assertTrue(e.getMessage().contains("test error"));
    }

    public void testToString() {

        JSONTokener t = new JSONTokener("test");
        assertTrue(t.toString().contains("0"));
    }

    public void testSetOrdered() throws JSONException {

        JSONTokener t = new JSONTokener("{\"b\":2,\"a\":1}");
        t.setOrdered(true);
        Object val = t.nextValue();
        assertTrue(val instanceof JSONObject);
    }

    public void testNextStringWithUnicode() throws JSONException {

        JSONTokener t = new JSONTokener("\"unicode\\u0041\"");
        t.next();
        String result = t.nextString('"');
        assertEquals("unicodeA", result);
    }

    public void testNextStringWithBackslashEscape() throws JSONException {

        JSONTokener t = new JSONTokener("\"back\\\\slash\"");
        t.next();
        assertEquals("back\\slash", t.nextString('"'));
    }

    public void testNextStringWithFormFeed() throws JSONException {

        JSONTokener t = new JSONTokener("\"form\\ffeed\"");
        t.next();
        assertEquals("form\ffeed", t.nextString('"'));
    }

    public void testNextStringWithCarriageReturn() throws JSONException {

        JSONTokener t = new JSONTokener("\"cr\\rreturn\"");
        t.next();
        assertEquals("cr\rreturn", t.nextString('"'));
    }

    public void testNextStringWithBackspace() throws JSONException {

        JSONTokener t = new JSONTokener("\"back\\bspace\"");
        t.next();
        assertEquals("back\bspace", t.nextString('"'));
    }

    public void testNextCleanSlashNotComment() throws JSONException {

        JSONTokener t = new JSONTokener("/a");
        assertEquals('/', t.nextClean());
    }
}
