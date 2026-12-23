package de.fhg.iais.roberta.factory;

import java.util.Collections;
import java.util.Properties;

import org.junit.Assert;
import org.junit.Test;

import de.fhg.iais.roberta.util.PluginProperties;
import de.fhg.iais.roberta.util.Util;

public class Ev3LegacyDefaultConfigurationTest {
    @Test
    public void onlyOldProgramsKeepTheOldTrackWidth() {
        for ( String robot : new String[] {"ev3dev", "ev3lejosv0", "ev3lejosv1", "ev3c4ev3", "xNN"} ) {
            Properties properties = Util.loadPropertiesRecursively("classpath:/" + robot + ".properties");
            RobotFactory factory = new RobotFactory(new PluginProperties(robot, "", "", properties));
            for ( String version : new String[] {"", " xmlversion=\"\"", " xmlversion=\"2.0\"", " xmlversion=\"3.0\"", " xmlversion=\"3.1\""} ) {
                String program = "<block_set robottype=\"ev3\"" + version + "></block_set>";
                String legacy = factory.getConfigurationDefaultLegacy(program);
                Assert.assertNotNull(robot + version, legacy);
                Assert.assertTrue(robot + version, legacy.contains("<field name=\"TRACK_WIDTH\">18</field>"));
                Assert.assertNull(robot + version, factory.getConfigurationDefaultLegacy(factory.markForCurrentConfigurationDefault(program)));
            }
            Assert.assertNull(robot, factory.getConfigurationDefaultLegacy("<block_set robottype=\"ev3\" xmlversion=\"3.2\"></block_set>"));
            String newProgram = factory.getProgramDefault(Collections.emptyList());
            Assert.assertNull("a new program must use the current configuration: " + robot, factory.getConfigurationDefaultLegacy(newProgram));
            Assert.assertTrue(robot, factory.getConfigurationDefault().contains("<field name=\"TRACK_WIDTH\">15.8</field>"));
        }
    }
}
