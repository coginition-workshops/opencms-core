
package org.opencms.json;

import java.io.StringWriter;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import junit.framework.TestCase;

public class TestJSONObject extends TestCase {

    public void testEmptyConstructor() {

        JSONObject jo = new JSONObject();
        assertEquals(0, jo.length());
        assertFalse(jo.keys().hasNext());
        assertEquals("{}", jo.toString());
    }

    public void testSortedConstructor() {

        JSONObject jo = new JSONObject(true);
        assertEquals(0, jo.length());
    }

    public void testStringConstructorSimple() throws JSONException {

        JSONObject jo = new JSONObject("{\"name\":\"OpenCms\",\"version\":12}");
        assertEquals("OpenCms", jo.getString("name"));
        assertEquals(12, jo.getInt("version"));
        assertEquals(2, jo.length());
    }

    public void testStringConstructorNested() throws JSONException {

        JSONObject jo = new JSONObject("{\"outer\":{\"inner\":\"value\"}}");
        JSONObject inner = jo.getJSONObject("outer");
        assertEquals("value", inner.getString("inner"));
    }

    public void testStringConstructorWithArray() throws JSONException {

        JSONObject jo = new JSONObject("{\"items\":[1,2,3]}");
        JSONArray arr = jo.getJSONArray("items");
        assertEquals(3, arr.length());
        assertEquals(1, arr.getInt(0));
        assertEquals(2, arr.getInt(1));
        assertEquals(3, arr.getInt(2));
    }

    public void testStringConstructorWithTypes() throws JSONException {

        JSONObject jo = new JSONObject(
            "{\"str\":\"hello\",\"num\":42,\"dbl\":3.14,\"bool\":true,\"nil\":null}");
        assertEquals("hello", jo.getString("str"));
        assertEquals(42, jo.getInt("num"));
        assertEquals(3.14, jo.getDouble("dbl"), 0.001);
        assertTrue(jo.getBoolean("bool"));
        assertTrue(jo.isNull("nil"));
    }

    public void testStringConstructorInvalidThrows() {

        try {
            new JSONObject("not json");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testStringConstructorEmptyObject() throws JSONException {

        JSONObject jo = new JSONObject("{}");
        assertEquals(0, jo.length());
    }

    public void testStringConstructorMissingCloseBrace() {

        try {
            new JSONObject("{\"key\":\"value\"");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testMapConstructor() throws JSONException {

        Map<String, Object> map = new HashMap<String, Object>();
        map.put("key1", "value1");
        map.put("key2", Integer.valueOf(42));
        JSONObject jo = new JSONObject(map);
        assertEquals("value1", jo.getString("key1"));
        assertEquals(42, jo.getInt("key2"));
    }

    public void testMapConstructorNull() {

        JSONObject jo = new JSONObject((Map<String, Object>)null);
        assertEquals(0, jo.length());
    }

    public void testSubsetConstructor() throws JSONException {

        JSONObject source = new JSONObject("{\"a\":1,\"b\":2,\"c\":3}");
        JSONObject subset = new JSONObject(source, new String[]{"a", "c"});
        assertEquals(1, subset.getInt("a"));
        assertEquals(3, subset.getInt("c"));
        assertFalse(subset.has("b"));
    }

    public void testSubsetConstructorMissingKeys() throws JSONException {

        JSONObject source = new JSONObject("{\"a\":1}");
        JSONObject subset = new JSONObject(source, new String[]{"a", "missing"});
        assertEquals(1, subset.getInt("a"));
        assertFalse(subset.has("missing"));
    }

    public void testPutAndGet() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("string", "hello");
        jo.put("int", 42);
        jo.put("long", 123456789L);
        jo.put("double", 3.14);
        jo.put("bool", true);

        assertEquals("hello", jo.getString("string"));
        assertEquals(42, jo.getInt("int"));
        assertEquals(123456789L, jo.getLong("long"));
        assertEquals(3.14, jo.getDouble("double"), 0.001);
        assertTrue(jo.getBoolean("bool"));
    }

    public void testPutChaining() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("a", 1).put("b", 2).put("c", 3);
        assertEquals(3, jo.length());
    }

    public void testPutOverwrite() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("key", "original");
        jo.put("key", "updated");
        assertEquals("updated", jo.getString("key"));
        assertEquals(1, jo.length());
    }

    public void testPutNullKey() {

        JSONObject jo = new JSONObject();
        try {
            jo.put(null, "value");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testPutOpt() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.putOpt("key", "value");
        assertEquals("value", jo.getString("key"));
        jo.putOpt(null, "value2");
        assertEquals(1, jo.length());
        jo.putOpt("key2", null);
        assertEquals(1, jo.length());
    }

    public void testGetMissingKeyThrows() {

        JSONObject jo = new JSONObject();
        try {
            jo.get("missing");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGetBooleanInvalid() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("num", 42);
        try {
            jo.getBoolean("num");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGetBooleanFromString() throws JSONException {

        JSONObject jo = new JSONObject("{\"t\":\"true\",\"f\":\"false\"}");
        assertTrue(jo.getBoolean("t"));
        assertFalse(jo.getBoolean("f"));
    }

    public void testGetDoubleInvalid() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("str", "notanumber");
        try {
            jo.getDouble("str");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGetJSONArrayInvalid() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("str", "notarray");
        try {
            jo.getJSONArray("str");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGetJSONObjectInvalid() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("str", "notobject");
        try {
            jo.getJSONObject("str");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testHas() throws JSONException {

        JSONObject jo = new JSONObject("{\"key\":\"value\"}");
        assertTrue(jo.has("key"));
        assertFalse(jo.has("missing"));
    }

    public void testIsNull() throws JSONException {

        JSONObject jo = new JSONObject("{\"nil\":null,\"val\":\"something\"}");
        assertTrue(jo.isNull("nil"));
        assertFalse(jo.isNull("val"));
        assertTrue(jo.isNull("missing"));
    }

    public void testOpt() throws JSONException {

        JSONObject jo = new JSONObject("{\"key\":\"value\"}");
        assertEquals("value", jo.opt("key"));
        assertNull(jo.opt("missing"));
        assertNull(jo.opt(null));
    }

    public void testOptBoolean() throws JSONException {

        JSONObject jo = new JSONObject("{\"t\":true,\"f\":false}");
        assertTrue(jo.optBoolean("t"));
        assertFalse(jo.optBoolean("f"));
        assertFalse(jo.optBoolean("missing"));
        assertTrue(jo.optBoolean("missing", true));
    }

    public void testOptDouble() throws JSONException {

        JSONObject jo = new JSONObject("{\"num\":3.14}");
        assertEquals(3.14, jo.optDouble("num"), 0.001);
        assertTrue(Double.isNaN(jo.optDouble("missing")));
        assertEquals(99.9, jo.optDouble("missing", 99.9), 0.001);
    }

    public void testOptInt() throws JSONException {

        JSONObject jo = new JSONObject("{\"num\":42}");
        assertEquals(42, jo.optInt("num"));
        assertEquals(0, jo.optInt("missing"));
        assertEquals(99, jo.optInt("missing", 99));
    }

    public void testOptLong() throws JSONException {

        JSONObject jo = new JSONObject("{\"num\":123456789}");
        assertEquals(123456789L, jo.optLong("num"));
        assertEquals(0L, jo.optLong("missing"));
        assertEquals(99L, jo.optLong("missing", 99L));
    }

    public void testOptString() throws JSONException {

        JSONObject jo = new JSONObject("{\"key\":\"value\"}");
        assertEquals("value", jo.optString("key"));
        assertEquals("", jo.optString("missing"));
        assertEquals("default", jo.optString("missing", "default"));
    }

    public void testOptJSONArray() throws JSONException {

        JSONObject jo = new JSONObject("{\"arr\":[1,2],\"str\":\"notarray\"}");
        assertNotNull(jo.optJSONArray("arr"));
        assertNull(jo.optJSONArray("str"));
        assertNull(jo.optJSONArray("missing"));
    }

    public void testOptJSONObject() throws JSONException {

        JSONObject jo = new JSONObject("{\"obj\":{\"a\":1},\"str\":\"notobj\"}");
        assertNotNull(jo.optJSONObject("obj"));
        assertNull(jo.optJSONObject("str"));
        assertNull(jo.optJSONObject("missing"));
    }

    public void testRemove() throws JSONException {

        JSONObject jo = new JSONObject("{\"a\":1,\"b\":2}");
        jo.remove("a");
        assertFalse(jo.has("a"));
        assertEquals(1, jo.length());
    }

    public void testKeys() throws JSONException {

        JSONObject jo = new JSONObject("{\"a\":1,\"b\":2,\"c\":3}");
        int count = 0;
        Iterator<String> keys = jo.keys();
        while (keys.hasNext()) {
            keys.next();
            count++;
        }
        assertEquals(3, count);
    }

    public void testKeySet() throws JSONException {

        JSONObject jo = new JSONObject("{\"a\":1,\"b\":2}");
        Set<String> keys = jo.keySet();
        assertEquals(2, keys.size());
        assertTrue(keys.contains("a"));
        assertTrue(keys.contains("b"));
    }

    public void testNames() throws JSONException {

        JSONObject jo = new JSONObject("{\"x\":1,\"y\":2}");
        JSONArray names = jo.names();
        assertNotNull(names);
        assertEquals(2, names.length());
    }

    public void testNamesEmpty() {

        JSONObject jo = new JSONObject();
        assertNull(jo.names());
    }

    public void testAccumulate() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.accumulate("key", "val1");
        assertEquals("val1", jo.getString("key"));
        jo.accumulate("key", "val2");
        JSONArray arr = jo.getJSONArray("key");
        assertEquals(2, arr.length());
        assertEquals("val1", arr.getString(0));
        assertEquals("val2", arr.getString(1));
        jo.accumulate("key", "val3");
        arr = jo.getJSONArray("key");
        assertEquals(3, arr.length());
    }

    public void testAppend() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.append("key", "val1");
        JSONArray arr = jo.getJSONArray("key");
        assertEquals(1, arr.length());
        jo.append("key", "val2");
        arr = jo.getJSONArray("key");
        assertEquals(2, arr.length());
    }

    public void testAppendNonArray() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("key", "string");
        try {
            jo.append("key", "val");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testMergeOverwrite() throws JSONException {

        JSONObject jo1 = new JSONObject("{\"a\":1,\"b\":2}");
        JSONObject jo2 = new JSONObject("{\"b\":99,\"c\":3}");
        jo1.merge(jo2, true, false);
        assertEquals(1, jo1.getInt("a"));
        assertEquals(99, jo1.getInt("b"));
        assertEquals(3, jo1.getInt("c"));
    }

    public void testMergeNoOverwrite() throws JSONException {

        JSONObject jo1 = new JSONObject("{\"a\":1,\"b\":2}");
        JSONObject jo2 = new JSONObject("{\"b\":99,\"c\":3}");
        jo1.merge(jo2, false, false);
        assertEquals(1, jo1.getInt("a"));
        assertEquals(2, jo1.getInt("b"));
        assertEquals(3, jo1.getInt("c"));
    }

    public void testMergeDeep() throws JSONException {

        JSONObject jo1 = new JSONObject("{\"nested\":{\"a\":1,\"b\":2}}");
        JSONObject jo2 = new JSONObject("{\"nested\":{\"b\":99,\"c\":3}}");
        jo1.merge(jo2, true, true);
        JSONObject nested = jo1.getJSONObject("nested");
        assertEquals(1, nested.getInt("a"));
        assertEquals(99, nested.getInt("b"));
        assertEquals(3, nested.getInt("c"));
    }

    public void testToString() throws JSONException {

        JSONObject jo = new JSONObject(true);
        jo.put("b", 2);
        jo.put("a", 1);
        String s = jo.toString();
        assertTrue(s.contains("\"b\""));
        assertTrue(s.contains("\"a\""));
        assertTrue(s.startsWith("{"));
        assertTrue(s.endsWith("}"));
    }

    public void testToStringIndented() throws JSONException {

        JSONObject jo = new JSONObject(true);
        jo.put("key", "value");
        String s = jo.toString(2);
        assertTrue(s.contains("\n"));
        assertTrue(s.contains("key"));
    }

    public void testSortedKeys() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("c", 3);
        jo.put("a", 1);
        jo.put("b", 2);
        Iterator<String> sorted = jo.sortedKeys();
        assertEquals("a", sorted.next());
        assertEquals("b", sorted.next());
        assertEquals("c", sorted.next());
    }

    public void testToJSONArray() throws JSONException {

        JSONObject jo = new JSONObject("{\"a\":1,\"b\":2,\"c\":3}");
        JSONArray names = new JSONArray();
        names.put("a");
        names.put("c");
        JSONArray values = jo.toJSONArray(names);
        assertEquals(2, values.length());
        assertEquals(1, values.getInt(0));
        assertEquals(3, values.getInt(1));
    }

    public void testToJSONArrayNull() throws JSONException {

        JSONObject jo = new JSONObject("{\"a\":1}");
        assertNull(jo.toJSONArray(null));
        assertNull(jo.toJSONArray(new JSONArray()));
    }

    public void testWrite() throws JSONException {

        JSONObject jo = new JSONObject("{\"key\":\"value\"}");
        StringWriter sw = new StringWriter();
        jo.write(sw);
        String output = sw.toString();
        assertTrue(output.contains("key"));
        assertTrue(output.contains("value"));
    }

    public void testDoubleToString() {

        assertEquals("1", JSONObject.doubleToString(1.0));
        assertEquals("3.14", JSONObject.doubleToString(3.14));
        assertEquals("null", JSONObject.doubleToString(Double.NaN));
        assertEquals("null", JSONObject.doubleToString(Double.POSITIVE_INFINITY));
        assertEquals("null", JSONObject.doubleToString(Double.NEGATIVE_INFINITY));
    }

    public void testNumberToString() throws JSONException {

        assertEquals("42", JSONObject.numberToString(Integer.valueOf(42)));
        assertEquals("3.14", JSONObject.numberToString(Double.valueOf(3.14)));
        assertEquals("0", JSONObject.numberToString(Integer.valueOf(0)));
    }

    public void testNumberToStringNull() {

        try {
            JSONObject.numberToString(null);
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testNumberToStringNaN() {

        try {
            JSONObject.numberToString(Double.valueOf(Double.NaN));
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testQuote() {

        assertEquals("\"\"", JSONObject.quote(null));
        assertEquals("\"\"", JSONObject.quote(""));
        assertEquals("\"hello\"", JSONObject.quote("hello"));
        assertEquals("\"he\\\"llo\"", JSONObject.quote("he\"llo"));
        assertEquals("\"back\\\\slash\"", JSONObject.quote("back\\slash"));
        assertEquals("\"line\\nbreak\"", JSONObject.quote("line\nbreak"));
        assertEquals("\"tab\\there\"", JSONObject.quote("tab\there"));
    }

    public void testQuoteControlChars() {

        String quoted = JSONObject.quote("\b\f\r");
        assertTrue(quoted.contains("\\b"));
        assertTrue(quoted.contains("\\f"));
        assertTrue(quoted.contains("\\r"));
    }

    public void testValueToString() throws JSONException {

        assertEquals("null", JSONObject.valueToString(null));
        assertEquals("null", JSONObject.valueToString(JSONObject.NULL));
        assertEquals("42", JSONObject.valueToString(Integer.valueOf(42)));
        assertEquals("true", JSONObject.valueToString(Boolean.TRUE));
        assertEquals("\"hello\"", JSONObject.valueToString("hello"));
    }

    public void testGetNamesFromObject() {

        assertNull(JSONObject.getNames((Object)null));
    }

    public void testGetNamesFromJSONObject() throws JSONException {

        JSONObject jo = new JSONObject("{\"a\":1,\"b\":2}");
        String[] names = JSONObject.getNames(jo);
        assertNotNull(names);
        assertEquals(2, names.length);
    }

    public void testGetNamesFromEmptyJSONObject() {

        JSONObject jo = new JSONObject();
        assertNull(JSONObject.getNames(jo));
    }

    public void testNullObject() {

        assertEquals("null", JSONObject.NULL.toString());
        assertTrue(JSONObject.NULL.equals(null));
        assertTrue(JSONObject.NULL.equals(JSONObject.NULL));
        assertFalse(JSONObject.NULL.equals("something"));
    }

    public void testConstructFromStringWithComments() throws JSONException {

        JSONObject jo = new JSONObject("{\"key\":\"value\" /* comment */ }");
        assertEquals("value", jo.getString("key"));
    }

    public void testConstructFromStringWithSingleQuotes() throws JSONException {

        JSONObject jo = new JSONObject("{'key':'value'}");
        assertEquals("value", jo.getString("key"));
    }

    public void testConstructFromStringWithEquals() throws JSONException {

        JSONObject jo = new JSONObject("{key=value}");
        assertEquals("value", jo.getString("key"));
    }

    public void testConstructFromStringWithSemicolon() throws JSONException {

        JSONObject jo = new JSONObject("{\"a\":1;\"b\":2}");
        assertEquals(1, jo.getInt("a"));
        assertEquals(2, jo.getInt("b"));
    }

    public void testConstructFromStringWithTrailingComma() throws JSONException {

        JSONObject jo = new JSONObject("{\"a\":1,\"b\":2,}");
        assertEquals(1, jo.getInt("a"));
        assertEquals(2, jo.getInt("b"));
    }

    public void testLargeNestedStructure() throws JSONException {

        StringBuilder sb = new StringBuilder();
        sb.append("{\"level1\":{\"level2\":{\"level3\":{\"value\":\"deep\"}}}}");
        JSONObject jo = new JSONObject(sb.toString());
        assertEquals(
            "deep",
            jo.getJSONObject("level1").getJSONObject("level2").getJSONObject("level3").getString("value"));
    }

    public void testSpecialCharactersInValues() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("unicode", "\u00e9\u00e8\u00ea");
        jo.put("newline", "line1\nline2");
        jo.put("tab", "col1\tcol2");
        String s = jo.toString();
        assertNotNull(s);
        JSONObject parsed = new JSONObject(s);
        assertEquals("line1\nline2", parsed.getString("newline"));
        assertEquals("col1\tcol2", parsed.getString("tab"));
    }

    public void testEmptyStringKey() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("", "emptykey");
        assertEquals("emptykey", jo.getString(""));
    }

    public void testNumericStringValues() throws JSONException {

        JSONObject jo = new JSONObject("{\"num\":\"42\"}");
        assertEquals("42", jo.getString("num"));
    }

    public void testPutBooleanValues() throws JSONException {

        JSONObject jo = new JSONObject();
        jo.put("t", true);
        jo.put("f", false);
        assertTrue(jo.getBoolean("t"));
        assertFalse(jo.getBoolean("f"));
    }
}
