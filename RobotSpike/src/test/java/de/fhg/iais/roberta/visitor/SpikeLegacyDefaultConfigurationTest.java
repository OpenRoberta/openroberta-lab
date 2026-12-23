package de.fhg.iais.roberta.visitor;

import java.util.Collections;
import java.util.Properties;

import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;

import de.fhg.iais.roberta.factory.RobotFactory;
import de.fhg.iais.roberta.util.PluginProperties;
import de.fhg.iais.roberta.util.Util;
import de.fhg.iais.roberta.util.XsltAndJavaTransformer;
import de.fhg.iais.roberta.util.ast.AstFactory;
import de.fhg.iais.roberta.util.basic.Pair;

/**
 * Programs saved with the default configuration don't store it. Programs with an xmlversion lower than 3.2 were written before the default configuration was
 * changed. They must get the old one, because it contains the track width and the names of the keys ("links" and "rechts") the program was written for.
 */
public class SpikeLegacyDefaultConfigurationTest {
    private static final String LEGACY_PROGRAM = Util.readResourceContent("/visitors/spike_legacy_default_program.xml");
    private static final String NEW_PROGRAM = LEGACY_PROGRAM.replace("xmlversion=\"3.1\"", "xmlversion=\"3.2\"").replace(">links<", ">L<").replace(">rechts<", ">R<");

    private static RobotFactory[] factories;

    @BeforeClass
    public static void setup() {
        AstFactory.loadBlocks();
        factories = new RobotFactory[] {factory("spike"), factory("spikePybricks")};
    }

    private static RobotFactory factory(String robot) {
        Properties properties = Util.loadPropertiesRecursively("classpath:/" + robot + ".properties");
        return new RobotFactory(new PluginProperties(robot, "", "", properties));
    }

    @Test
    public void oldProgramGetsTheLegacyConfiguration() {
        for ( RobotFactory factory : factories ) {
            Pair<String, String> transformed = new XsltAndJavaTransformer().transform(factory, LEGACY_PROGRAM, null);
            Assert.assertTrue(transformed.getFirst().contains("<field name=\"SENSORPORT\">links</field>"));
            Assert.assertTrue(transformed.getFirst().contains("<field name=\"SENSORPORT\">rechts</field>"));
            String config = transformed.getSecond();
            Assert.assertTrue(config.contains("<field name=\"BRICK_TRACK_WIDTH\">11.5</field>"));
            Assert.assertTrue(config.contains("<field name=\"NAME\">links</field>"));
            Assert.assertTrue(config.contains("<field name=\"NAME\">rechts</field>"));
        }
    }

    @Test
    public void newProgramGetsTheCurrentConfiguration() {
        for ( RobotFactory factory : factories ) {
            Assert.assertNull(new XsltAndJavaTransformer().transform(factory, NEW_PROGRAM, null).getSecond());
            Assert.assertTrue(factory.getConfigurationDefault().contains("<field name=\"BRICK_TRACK_WIDTH\">8.2</field>"));
            String program = factory.getProgramDefault(Collections.emptyList());
            Assert.assertNull("a new program must use the current configuration", factory.getConfigurationDefaultLegacy(program));
        }
    }

    @Test
    public void ownConfigurationOfAnOldProgramIsKept() {
        for ( RobotFactory factory : factories ) {
            String ownConfig = factory.getConfigurationDefault().replace(">8.2<", ">9.9<");
            Assert.assertTrue(new XsltAndJavaTransformer().transform(factory, LEGACY_PROGRAM, ownConfig).getSecond().contains(">9.9</field>"));
        }
    }

    @Test
    public void oldProgramSavedWithTheCurrentDefaultConfigurationIsMarked() {
        for ( RobotFactory factory : factories ) {
            String marked = factory.markForCurrentConfigurationDefault(LEGACY_PROGRAM);
            Assert.assertEquals(1, marked.split("xmlversion=", -1).length - 1);
            Assert.assertTrue(marked.contains(" xmlversion=\"3.2\""));
            Assert.assertNull(factory.getConfigurationDefaultLegacy(marked));
            Assert.assertEquals(NEW_PROGRAM, factory.markForCurrentConfigurationDefault(NEW_PROGRAM));
        }
    }
}
