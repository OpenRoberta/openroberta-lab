package de.fhg.iais.roberta.util;

import java.util.Map;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class UtilTest {
    @Test
    public void testJavaIdentifier() {
        assertTrue(Util.isValidJavaIdentifier("P"));
        assertTrue(Util.isValidJavaIdentifier("Pid"));
        assertTrue(Util.isValidJavaIdentifier("€Pid_diP€"));
        assertTrue(Util.isValidJavaIdentifier("_ö_ä_ü_ß_"));
        assertTrue(Util.isValidJavaIdentifier("ö_ä_ü_ß"));
        assertTrue(Util.isValidJavaIdentifier("__üäö$€"));
        assertFalse(Util.isValidJavaIdentifier(null));
        assertFalse(Util.isValidJavaIdentifier(""));
        assertFalse(Util.isValidJavaIdentifier("1qay"));
        assertFalse(Util.isValidJavaIdentifier(" Pid"));
        assertFalse(Util.isValidJavaIdentifier("class"));
        assertFalse(Util.isValidJavaIdentifier("for"));
        
        assertTrue(Util.isSafeIdentifier("__üäö$€"));
        assertTrue(Util.isSafeIdentifier("if"));
        assertFalse(Util.isSafeIdentifier("x;y"));
        assertFalse(Util.isSafeIdentifier("x\ny"));
    }

    @Test
    public void testEmailAdresses() {
        assertTrue(Util.isValidEmailAddress("a@b.de"));
        assertTrue(Util.isValidEmailAddress("a@b.com"));
        assertTrue(Util.isValidEmailAddress("1.a.v.b@c.d.e.f.com"));
        assertFalse(Util.isValidEmailAddress(null));
        assertFalse(Util.isValidEmailAddress(""));
        assertFalse(Util.isValidEmailAddress(" "));
        assertFalse(Util.isValidEmailAddress("abcd"));
        assertFalse(Util.isValidEmailAddress("a@b"));
    }

    @Test
    public void testCreateMapOk() {
        Map<String, String> map = Util.createMap("1", "2", "3", "4");
        assertTrue(map.size() == 2);
        assertNull(map.get("2"));
        assertNull(map.get("5"));
        assertEquals("2", map.get("1"));
        assertEquals("4", map.get("3"));
    }

    @Test(expected = RuntimeException.class)
    public void testCreateMapException() {
        Util.createMap("1", "2", "3");
    }

    @Test
    public void testNormalizeDecimalConfigurationProperties() {
        Map<String, String> props = new java.util.LinkedHashMap<>();
        props.put("BRICK_WHEEL_DIAMETER", "5,6");
        props.put("BRICK_TRACK_WIDTH", "11.5");
        props.put("WHEEL_BASE", "0,5");
        props.put("ADDRESS", "0x3D");
        props.put("LAYERS", "2,3,1");
        Util.normalizeDecimalConfigurationProperties(props);
        assertEquals("5.6", props.get("BRICK_WHEEL_DIAMETER"));
        assertEquals("11.5", props.get("BRICK_TRACK_WIDTH"));
        assertEquals("0.5", props.get("WHEEL_BASE"));
        assertEquals("0x3D", props.get("ADDRESS"));
        assertEquals("2,3,1", props.get("LAYERS"));
    }
}
