
package org.opencms.json;

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collection;

import junit.framework.TestCase;

public class TestJSONArray extends TestCase {

    public void testEmptyConstructor() {

        JSONArray ja = new JSONArray();
        assertEquals(0, ja.length());
        assertEquals("[]", ja.toString());
    }

    public void testStringConstructorSimple() throws JSONException {

        JSONArray ja = new JSONArray("[1,2,3]");
        assertEquals(3, ja.length());
        assertEquals(1, ja.getInt(0));
        assertEquals(2, ja.getInt(1));
        assertEquals(3, ja.getInt(2));
    }

    public void testStringConstructorMixed() throws JSONException {

        JSONArray ja = new JSONArray("[\"hello\",42,true,null,3.14]");
        assertEquals("hello", ja.getString(0));
        assertEquals(42, ja.getInt(1));
        assertTrue(ja.getBoolean(2));
        assertTrue(ja.isNull(3));
        assertEquals(3.14, ja.getDouble(4), 0.001);
    }

    public void testStringConstructorNested() throws JSONException {

        JSONArray ja = new JSONArray("[[1,2],[3,4]]");
        assertEquals(2, ja.length());
        JSONArray inner1 = ja.getJSONArray(0);
        assertEquals(2, inner1.length());
        assertEquals(1, inner1.getInt(0));
    }

    public void testStringConstructorWithObjects() throws JSONException {

        JSONArray ja = new JSONArray("[{\"a\":1},{\"b\":2}]");
        assertEquals(2, ja.length());
        JSONObject obj1 = ja.getJSONObject(0);
        assertEquals(1, obj1.getInt("a"));
    }

    public void testStringConstructorEmpty() throws JSONException {

        JSONArray ja = new JSONArray("[]");
        assertEquals(0, ja.length());
    }

    public void testStringConstructorInvalid() {

        try {
            new JSONArray("not an array");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testCollectionConstructor() {

        Collection<Object> list = new ArrayList<Object>();
        list.add("hello");
        list.add(Integer.valueOf(42));
        list.add(Boolean.TRUE);
        JSONArray ja = new JSONArray(list);
        assertEquals(3, ja.length());
    }

    public void testCollectionConstructorNull() {

        JSONArray ja = new JSONArray((Collection<?>)null);
        assertEquals(0, ja.length());
    }

    public void testArrayConstructor() throws JSONException {

        int[] intArr = {1, 2, 3};
        JSONArray ja = new JSONArray(intArr);
        assertEquals(3, ja.length());
        assertEquals(1, ja.getInt(0));
        assertEquals(2, ja.getInt(1));
        assertEquals(3, ja.getInt(2));
    }

    public void testArrayConstructorStrings() throws JSONException {

        String[] strArr = {"a", "b", "c"};
        JSONArray ja = new JSONArray(strArr);
        assertEquals(3, ja.length());
        assertEquals("a", ja.getString(0));
    }

    public void testArrayConstructorNotArray() {

        try {
            new JSONArray("string_not_array_object");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGet() throws JSONException {

        JSONArray ja = new JSONArray("[\"value\"]");
        assertEquals("value", ja.get(0));
    }

    public void testGetOutOfBounds() throws JSONException {

        JSONArray ja = new JSONArray("[1]");
        try {
            ja.get(5);
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGetBoolean() throws JSONException {

        JSONArray ja = new JSONArray("[true,false,\"true\",\"false\"]");
        assertTrue(ja.getBoolean(0));
        assertFalse(ja.getBoolean(1));
        assertTrue(ja.getBoolean(2));
        assertFalse(ja.getBoolean(3));
    }

    public void testGetBooleanInvalid() throws JSONException {

        JSONArray ja = new JSONArray("[42]");
        try {
            ja.getBoolean(0);
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGetDouble() throws JSONException {

        JSONArray ja = new JSONArray("[3.14,42,\"2.71\"]");
        assertEquals(3.14, ja.getDouble(0), 0.001);
        assertEquals(42.0, ja.getDouble(1), 0.001);
        assertEquals(2.71, ja.getDouble(2), 0.001);
    }

    public void testGetDoubleInvalid() throws JSONException {

        JSONArray ja = new JSONArray("[\"notanumber\"]");
        try {
            ja.getDouble(0);
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGetInt() throws JSONException {

        JSONArray ja = new JSONArray("[42,3.14]");
        assertEquals(42, ja.getInt(0));
        assertEquals(3, ja.getInt(1));
    }

    public void testGetLong() throws JSONException {

        JSONArray ja = new JSONArray("[123456789012]");
        assertEquals(123456789012L, ja.getLong(0));
    }

    public void testGetString() throws JSONException {

        JSONArray ja = new JSONArray("[\"hello\",42,true]");
        assertEquals("hello", ja.getString(0));
        assertEquals("42", ja.getString(1));
        assertEquals("true", ja.getString(2));
    }

    public void testGetJSONArray() throws JSONException {

        JSONArray ja = new JSONArray("[[1,2]]");
        JSONArray inner = ja.getJSONArray(0);
        assertEquals(2, inner.length());
    }

    public void testGetJSONArrayInvalid() throws JSONException {

        JSONArray ja = new JSONArray("[\"notarray\"]");
        try {
            ja.getJSONArray(0);
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testGetJSONObject() throws JSONException {

        JSONArray ja = new JSONArray("[{\"key\":\"value\"}]");
        JSONObject jo = ja.getJSONObject(0);
        assertEquals("value", jo.getString("key"));
    }

    public void testGetJSONObjectInvalid() throws JSONException {

        JSONArray ja = new JSONArray("[\"notobject\"]");
        try {
            ja.getJSONObject(0);
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testIsNull() throws JSONException {

        JSONArray ja = new JSONArray("[null,\"value\"]");
        assertTrue(ja.isNull(0));
        assertFalse(ja.isNull(1));
    }

    public void testOpt() throws JSONException {

        JSONArray ja = new JSONArray("[\"value\"]");
        assertEquals("value", ja.opt(0));
        assertNull(ja.opt(5));
        assertNull(ja.opt(-1));
    }

    public void testOptBoolean() throws JSONException {

        JSONArray ja = new JSONArray("[true]");
        assertTrue(ja.optBoolean(0));
        assertFalse(ja.optBoolean(5));
        assertTrue(ja.optBoolean(5, true));
    }

    public void testOptDouble() throws JSONException {

        JSONArray ja = new JSONArray("[3.14]");
        assertEquals(3.14, ja.optDouble(0), 0.001);
        assertTrue(Double.isNaN(ja.optDouble(5)));
        assertEquals(99.9, ja.optDouble(5, 99.9), 0.001);
    }

    public void testOptInt() throws JSONException {

        JSONArray ja = new JSONArray("[42]");
        assertEquals(42, ja.optInt(0));
        assertEquals(0, ja.optInt(5));
        assertEquals(99, ja.optInt(5, 99));
    }

    public void testOptLong() throws JSONException {

        JSONArray ja = new JSONArray("[123456789]");
        assertEquals(123456789L, ja.optLong(0));
        assertEquals(0L, ja.optLong(5));
        assertEquals(99L, ja.optLong(5, 99L));
    }

    public void testOptString() throws JSONException {

        JSONArray ja = new JSONArray("[\"hello\"]");
        assertEquals("hello", ja.optString(0));
        assertEquals("", ja.optString(5));
        assertEquals("default", ja.optString(5, "default"));
    }

    public void testOptJSONArray() throws JSONException {

        JSONArray ja = new JSONArray("[[1,2],\"notarray\"]");
        assertNotNull(ja.optJSONArray(0));
        assertNull(ja.optJSONArray(1));
        assertNull(ja.optJSONArray(5));
    }

    public void testOptJSONObject() throws JSONException {

        JSONArray ja = new JSONArray("[{\"a\":1},\"notobj\"]");
        assertNotNull(ja.optJSONObject(0));
        assertNull(ja.optJSONObject(1));
        assertNull(ja.optJSONObject(5));
    }

    public void testPutBoolean() {

        JSONArray ja = new JSONArray();
        ja.put(true);
        ja.put(false);
        assertEquals(2, ja.length());
    }

    public void testPutInt() {

        JSONArray ja = new JSONArray();
        ja.put(42);
        assertEquals(1, ja.length());
    }

    public void testPutDouble() throws JSONException {

        JSONArray ja = new JSONArray();
        ja.put(3.14);
        assertEquals(1, ja.length());
    }

    public void testPutDoubleInfinite() {

        JSONArray ja = new JSONArray();
        try {
            ja.put(Double.POSITIVE_INFINITY);
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testPutAtIndex() throws JSONException {

        JSONArray ja = new JSONArray();
        ja.put(0, "first");
        ja.put(1, "second");
        assertEquals("first", ja.getString(0));
        assertEquals("second", ja.getString(1));
    }

    public void testPutAtIndexPads() throws JSONException {

        JSONArray ja = new JSONArray();
        ja.put(3, "value");
        assertEquals(4, ja.length());
        assertTrue(ja.isNull(0));
        assertTrue(ja.isNull(1));
        assertTrue(ja.isNull(2));
        assertEquals("value", ja.getString(3));
    }

    public void testPutAtNegativeIndex() {

        JSONArray ja = new JSONArray();
        try {
            ja.put(-1, "value");
            fail("Should throw JSONException");
        } catch (JSONException e) {
            // expected
        }
    }

    public void testAppendArray() throws JSONException {

        JSONArray ja1 = new JSONArray("[1,2]");
        JSONArray ja2 = new JSONArray("[3,4]");
        ja1.append(ja2);
        assertEquals(4, ja1.length());
        assertEquals(1, ja1.getInt(0));
        assertEquals(4, ja1.getInt(3));
    }

    public void testContainsString() throws JSONException {

        JSONArray ja = new JSONArray("[\"hello\",\"world\"]");
        assertTrue(ja.containsString("hello"));
        assertFalse(ja.containsString("missing"));
    }

    public void testJoin() throws JSONException {

        JSONArray ja = new JSONArray("[1,2,3]");
        assertEquals("1, 2, 3", ja.join(", "));
    }

    public void testJoinStrings() throws JSONException {

        JSONArray ja = new JSONArray("[\"a\",\"b\",\"c\"]");
        String result = ja.join("-");
        assertEquals("\"a\"-\"b\"-\"c\"", result);
    }

    public void testToJSONObject() throws JSONException {

        JSONArray names = new JSONArray("[\"name\",\"age\"]");
        JSONArray values = new JSONArray("[\"OpenCms\",12]");
        JSONObject jo = values.toJSONObject(names);
        assertEquals("OpenCms", jo.getString("name"));
        assertEquals(12, jo.getInt("age"));
    }

    public void testToJSONObjectNull() throws JSONException {

        JSONArray ja = new JSONArray("[1,2]");
        assertNull(ja.toJSONObject(null));
        assertNull(ja.toJSONObject(new JSONArray()));
    }

    public void testToString() throws JSONException {

        JSONArray ja = new JSONArray("[1,\"hello\",true]");
        String s = ja.toString();
        assertEquals("[1,\"hello\",true]", s);
    }

    public void testToStringIndented() throws JSONException {

        JSONArray ja = new JSONArray("[1,2]");
        String s = ja.toString(2);
        assertTrue(s.contains("\n"));
    }

    public void testWrite() throws JSONException {

        JSONArray ja = new JSONArray("[1,2,3]");
        StringWriter sw = new StringWriter();
        ja.write(sw);
        String output = sw.toString();
        assertTrue(output.contains("1"));
        assertTrue(output.contains("2"));
        assertTrue(output.contains("3"));
    }

    public void testLargeArray() throws JSONException {

        JSONArray ja = new JSONArray();
        for (int i = 0; i < 1000; i++) {
            ja.put(i);
        }
        assertEquals(1000, ja.length());
        assertEquals(0, ja.getInt(0));
        assertEquals(999, ja.getInt(999));
    }

    public void testNestedArrays() throws JSONException {

        JSONArray outer = new JSONArray();
        JSONArray inner = new JSONArray();
        inner.put("innerVal");
        outer.put(inner);
        assertEquals(1, outer.length());
        assertEquals("innerVal", outer.getJSONArray(0).getString(0));
    }

    public void testStringConstructorWithTrailingComma() throws JSONException {

        JSONArray ja = new JSONArray("[1,2,3,]");
        assertEquals(3, ja.length());
    }

    public void testStringConstructorWithSemicolons() throws JSONException {

        JSONArray ja = new JSONArray("[1;2;3]");
        assertEquals(3, ja.length());
    }

    public void testEmptyStringElements() throws JSONException {

        JSONArray ja = new JSONArray("[\"\",,\"\"]");
        assertEquals(3, ja.length());
        assertEquals("", ja.getString(0));
    }

    public void testRoundTrip() throws JSONException {

        String original = "[1,\"hello\",true,null,{\"key\":\"value\"},[1,2]]";
        JSONArray ja = new JSONArray(original);
        String serialized = ja.toString();
        JSONArray parsed = new JSONArray(serialized);
        assertEquals(ja.length(), parsed.length());
        assertEquals(ja.getInt(0), parsed.getInt(0));
        assertEquals(ja.getString(1), parsed.getString(1));
        assertEquals(ja.getBoolean(2), parsed.getBoolean(2));
    }
}
