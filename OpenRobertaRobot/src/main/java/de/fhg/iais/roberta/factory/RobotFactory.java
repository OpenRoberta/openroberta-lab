package de.fhg.iais.roberta.factory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.json.JSONArray;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import de.fhg.iais.roberta.util.PluginProperties;
import de.fhg.iais.roberta.util.Util;
import de.fhg.iais.roberta.util.dbc.Assert;
import de.fhg.iais.roberta.util.dbc.DbcException;
import de.fhg.iais.roberta.worker.IWorker;

public class RobotFactory {
    private static final Logger LOG = LoggerFactory.getLogger(RobotFactory.class);

    private static final Pattern BLOCK_SET_TAG = Pattern.compile("<block_set[^>]*>");
    private static final Pattern XML_VERSION = Pattern.compile("\\sxmlversion=[\"']([^\"']*)[\"']");
    private static final List<String> NO_DEFINITIONS = Collections.emptyList();

    private final PluginProperties pluginProperties;
    private final BlocklyDropdownFactory blocklyDropdown2EnumFactory;
    private final List<String> beginnerToolbox;
    private final List<String> expertToolbox;
    private final List<String> programDefault;
    private final List<String> configurationToolbox;
    private final String configurationDefault;
    private final String configurationDefaultLegacy; // null, if the default configuration was never changed
    private final String configurationDefaultLegacyBeforeXmlVersion; // null, if the default configuration was never changed
    private Map<String, IWorker> workers = new HashMap<>(); //worker type to implementing class(es) collect->de.fhg.iais.roberta.visitor.collect.Ev3UsedHardwareCollectorWorker
    private Map<String, List<String>> workflows = new HashMap<>(); //workflow name to a list of types of applicable workers: showsource->collect,generate

    public RobotFactory(PluginProperties pluginProperties) {
        this.pluginProperties = pluginProperties;
        this.blocklyDropdown2EnumFactory = new BlocklyDropdownFactory();
        this.beginnerToolbox = Util.readResourceContentAsTemplate(this.pluginProperties.getStringProperty("robot.program.toolbox.beginner"));
        this.expertToolbox = Util.readResourceContentAsTemplate(this.pluginProperties.getStringProperty("robot.program.toolbox.expert"));
        this.programDefault = Util.readResourceContentAsTemplate(this.pluginProperties.getStringProperty("robot.program.default"));
        this.configurationToolbox = Util.readResourceContentAsTemplate(this.pluginProperties.getStringProperty("robot.configuration.toolbox"));
        // A configuration must NOT contain #ifdefs
        this.configurationDefault = Util.readResourceContent(this.pluginProperties.getStringProperty("robot.configuration.default"));
        String legacyResource = this.pluginProperties.getStringProperty("robot.configuration.default.legacy");
        if ( legacyResource == null ) {
            this.configurationDefaultLegacy = null;
            this.configurationDefaultLegacyBeforeXmlVersion = null;
        } else {
            this.configurationDefaultLegacy = Util.readResourceContent(legacyResource);
            this.configurationDefaultLegacyBeforeXmlVersion =
                this.pluginProperties.getStringProperty("robot.configuration.default.legacy.before.xmlversion").trim();
        }
        loadWorkers();
    }

    public PluginProperties getPluginProperties() {
        return this.pluginProperties;
    }

    public BlocklyDropdownFactory getBlocklyDropdownFactory() {
        return this.blocklyDropdown2EnumFactory;
    }

    public final String getSourceCodeFileExtension() {
        return this.pluginProperties.getStringProperty("robot.plugin.fileExtension.source");
    }

    public final String getBinaryFileExtension() {
        return this.pluginProperties.getStringProperty("robot.plugin.fileExtension.binary");
    }

    public final String getGroup() {
        String group = this.pluginProperties.getStringProperty("robot.plugin.group");
        return group != null && !group.equals("") ? group : this.pluginProperties.getRobotName();
    }

    public final String getProgramToolboxBeginner(List<String> extensions) {
        return Util.applyTemplate(this.beginnerToolbox, extensions);
    }

    public final String getProgramToolboxExpert(List<String> extensions) {
        return Util.applyTemplate(this.expertToolbox, extensions);
    }

    public final String getProgramDefault(List<String> extensions) {
        return Util.applyTemplate(this.programDefault, extensions);
    }

    public final String getConfigurationToolbox(List<String> extensions) {
        return Util.applyTemplate(this.configurationToolbox, extensions);
    }

    public final String getConfigurationDefault() {
        return this.configurationDefault;
    }

    /**
     * programs using the default configuration don't store it. If the default configuration of a robot is changed, programs written before that change must
     * keep the configuration they were written for. They are recognized by their xmlversion.
     *
     * @param programText the program xml
     * @return the legacy default configuration, if the program was written before the default configuration was changed; null, if the current default
     *         configuration has to be used
     */
    public final String getConfigurationDefaultLegacy(String programText) {
        return isBeforeChangeOfConfigurationDefault(programText) ? this.configurationDefaultLegacy : null;
    }

    /**
     * mark a program as written for the <b>current</b> default configuration. Must be called when a program is saved with the default configuration: this may
     * be an old program, whose legacy configuration was replaced by the current default configuration.
     *
     * @param programText the program xml
     * @return the program xml with an xmlversion, that belongs to the current default configuration
     */
    public final String markForCurrentConfigurationDefault(String programText) {
        if ( !isBeforeChangeOfConfigurationDefault(programText) ) {
            return programText;
        }
        String version = " xmlversion=\"" + this.configurationDefaultLegacyBeforeXmlVersion + "\"";
        Matcher blockSet = BLOCK_SET_TAG.matcher(programText);
        if ( !blockSet.find() ) {
            return programText;
        }
        String tag = XML_VERSION.matcher(blockSet.group()).replaceAll("").replaceFirst("<block_set", "<block_set" + version);
        return programText.substring(0, blockSet.start()) + tag + programText.substring(blockSet.end());
    }

    private boolean isBeforeChangeOfConfigurationDefault(String programText) {
        if ( this.configurationDefaultLegacy == null ) {
            return false;
        }
        Matcher blockSet = BLOCK_SET_TAG.matcher(programText);
        Matcher version = XML_VERSION.matcher(blockSet.find() ? blockSet.group() : "");
        // very old programs have no or an empty xmlversion
        return !version.find() || version.group(1).isEmpty() || Util.versionCompare(version.group(1), this.configurationDefaultLegacyBeforeXmlVersion) < 0;
    }

    public final String getRealName() {
        return this.pluginProperties.getStringProperty("robot.real.name");
    }

    public final boolean hasSim() {
        return !this.pluginProperties.getStringProperty("robot.plugin.workflow.getsimulationcode").equals("do.nothing");
    }

    public final boolean hasMultipleSim() {
        String p = this.pluginProperties.getStringProperty("robot.multisim");
        return p != null && p.equals("true");
    }

    public boolean hasMarkerSim() {
        String p = this.pluginProperties.getStringProperty("robot.markersim");
        return p != null && p.equals("true");
    }

    public final String getPluginSim() {
        return this.pluginProperties.getStringProperty("robot.pluginSim");
    }

    public final String nnProperty() {
        String p = this.pluginProperties.getStringProperty("robot.nn");
        return p == null ? "never" : p;
    }

    public final JSONArray getNNActivations() {
        String values = this.pluginProperties.getStringProperty("robot.nn.activations");
        if ( values == null ) {
            return new JSONArray();
        } else {
            List<String> activations = Stream.of(values.trim().split("\\s*,\\s*")).collect(Collectors.toList());
            return new JSONArray(activations);
        }
    }

    public boolean hasWebotsSim() {
        return this.pluginProperties.getStringProperty("robot.webots.sim") != null && this.pluginProperties.getStringProperty("robot.webots.sim").equals("true");
    }

    public String getWebotsUrl() {
        return this.pluginProperties.getStringProperty("robot.webots.url");
    }

    public final String getInfoDE() {
        String robotInfoDE = this.pluginProperties.getStringProperty("robot.info.de");
        if ( robotInfoDE == null ) {
            return "#";
        } else {
            return robotInfoDE;
        }
    }

    public final String getInfoEN() {
        String robotInfoEN = this.pluginProperties.getStringProperty("robot.info.en");
        if ( robotInfoEN == null ) {
            return "#";
        } else {
            return robotInfoEN;
        }
    }

    public final List<String> getFreePins() {
        String freePinsString = this.pluginProperties.getStringProperty("free.pins");
        if ( freePinsString == null ) {
            return Collections.emptyList();
        } else {
            return Arrays.asList(freePinsString.split("\\s*,\\s*"));
        }
    }

    public final String getRobotAnnouncement() {
        return this.pluginProperties.getStringProperty("robot.announcement");
    }

    public final String getVendor() {
        return this.pluginProperties.getStringProperty("robot.vendor");
    }

    public final boolean hasConfiguration() {
        return Boolean.parseBoolean(this.pluginProperties.getStringProperty("robot.configuration"));
    }

    public final String getConfigurationType() {
        String configurationType = this.pluginProperties.getStringProperty("robot.configuration.type");
        if ( configurationType == null ) {
            throw new DbcException("no property robot.configuration.type");
        } else if ( configurationType.equals("new") ) {
            return "new";
        }
        if ( configurationType.startsWith("old") ) {
            return "old";
        } else {
            throw new DbcException("invalid property robot.configuration.type");
        }
    }

    public final String optSensorPrefix() {
        String configurationType = this.pluginProperties.getStringProperty("robot.configuration.type");
        return configurationType.substring(4);
    }

    public final String optTopBlockOfOldConfiguration() {
        return this.pluginProperties.getStringProperty("robot.configuration.old.toplevelblock");
    }

    public final String getCommandline() {
        return this.pluginProperties.getStringProperty("robot.connection.commandLine");
    }

    public final String getSignature() {
        return this.pluginProperties.getStringProperty("robot.connection.signature");
    }

    public final String getMenuVersion() {
        return this.pluginProperties.getStringProperty("robot.menu.version");
    }

    public final String getFirmwareDefaultProgramName() {
        return this.pluginProperties.getStringProperty("robot.factory.default");
    }

    private void loadWorkers() {
        LOG.trace("Loading workers...");
        this.pluginProperties.getPluginProperties().forEach((k, v) -> {
            if ( k.toString().startsWith("robot.plugin.worker") ) {
                String[] workersForType = k.toString().split("robot\\.plugin\\.worker\\.");
                String workersType = workersForType[workersForType.length - 1];
                List<String> workerClassNames = Stream.of(v.toString().trim().split("\\s*,\\s*")).collect(Collectors.toList());
                workerClassNames.forEach(workerClassName -> {
                    workerClassName = workerClassName.trim();
                    LOG.trace("Loading worker {}", workerClassName);
                    try {
                        IWorker newWorker = (IWorker) Class.forName(workerClassName).getDeclaredConstructor().newInstance();
                        Assert.isNull(this.workers.put(workersType, newWorker));
                    } catch ( Exception e ) {
                        throw new DbcException("Worker class:" + workerClassName + " is invalid", e);
                    }
                });
            }
            if ( k.toString().startsWith("robot.plugin.workflow") ) {
                String[] workflowsForType = k.toString().split("\\.");
                String workflowName = workflowsForType[workflowsForType.length - 1];
                this.workflows.put(workflowName, Stream.of(v.toString().trim().split("\\s*,\\s*")).collect(Collectors.toList()));
            }
        });

    }

    public List<IWorker> getWorkerPipe(String workflow) {
        List<String> workerTypes = this.workflows.get(workflow);
        Assert.notNull(workerTypes, "Workflow %s is null for robot %s, check the properties", workflow, getRealName());
        if ( workerTypes.size() == 1 && "do.nothing".equals(workerTypes.get(0)) ) {
            // handle the special case, that the workflow is empty for this robot plugin
            return Collections.emptyList();
        }
        List<IWorker> workerPipe = new ArrayList<>();
        for ( String type : workerTypes ) {
            IWorker worker = this.workers.get(type);
            Assert.notNull(worker, "Worker for type %s is null, check the properties, worker names may not match", type);
            workerPipe.add(worker);
        }
        return workerPipe;
    }

    public Set<String> getWorkflows() {
        return Collections.unmodifiableSet(this.workflows.keySet());
    }

    public boolean hasWorkflow(String workflow) {
        return this.workflows.get(workflow) != null;
    }
}
