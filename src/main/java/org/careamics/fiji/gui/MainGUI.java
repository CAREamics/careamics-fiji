package org.careamics.fiji.gui;

import java.util.Arrays;
import java.util.HashMap;
import java.awt.*;
import java.net.URI;
import java.net.URISyntaxException;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

import ij.ImagePlus;
import ij.WindowManager;
import org.scijava.log.LogService;

import org.careamics.fiji.Config;
import org.careamics.fiji.gui.bmz.ExportDialog;


public class MainGUI extends JFrame {
    public static final String START_TRAINING = "startTraining";
    public static final String START_PREDICTION = "startPrediction";
    public static final String CANCEL_REQUESTED = "cancelRequested";
    public static final String EXPORT_MODEL = "exportModel";
    public static final String EXPORT_CHECKPOINT = "checkpoint";
    public static final String EXPORT_BMZ = "bmz";

    protected JTabbedPane tabbedPane;
    protected JTextField experimentNameField;
    protected AxesComboBox axesCombobox;
    protected JCheckBox patch3DCheckBox;
    protected JSpinner patchYXSpin;
    protected JSpinner patchZSpin;
    protected JSpinner batchSizeSpin;
    protected JSpinner numEpochsSpin;
    protected JSpinner numStepsSpin;
    protected JCheckBox n2v2CheckBox;
    protected JProgressBar trainProgressBar;
    protected JProgressBar valProgressBar;
    protected JButton trainButton;
    protected JButton trainStopButton;

    protected JCheckBox tilingCheckBox;
    protected JSpinner xyTileSizeSpin;
    protected JSpinner zTileSizeSpin;
    protected JSpinner predBatchSizeSpin;
    protected JCheckBox pred3DCheckBox;
    protected JProgressBar predProgressBar;
    protected JButton predictionButton;
    protected JButton predictionStopButton;
    
    protected Config config;
    protected String axes = "XY";
    protected String imgName;
    protected Integer numChannels;
    protected Integer numSlices;
    protected Integer numFrames;
    
    protected InputDataPanel trainDataPanel;
    protected InputDataPanel predictionDataPanel;
    protected boolean modelFromDisk;
    protected String checkpointPath;
    protected String defaultCoverImagePath;
    protected HashMap<String, Object> modelSpecs;

    protected LogService logger;


    public static void main(final String[] args) {
        // final LogService logger = null;
        final MainGUI mainGUI = new MainGUI(null);
    }

    public MainGUI(LogService logger) {
        super("CAREamics");
        this.logger = logger;
        
        JPanel mainPanel = new JPanel(new GridBagLayout());
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        gbc.weighty = 0;
        // add title panel
        mainPanel.add(createTitlePanel(), gbc);
        
        // create tabs for training, prediction, and export panels
        this.tabbedPane = new JTabbedPane();
        this.tabbedPane.addTab("Training", createTrainingPanel());
        this.tabbedPane.addTab("Prediction", createPredictionPanel());
        this.tabbedPane.addTab("Export", createExportPanel());
        // disable the export tab initially
        tabbedPane.setEnabledAt(2, false);
        gbc.gridy++;
        gbc.weighty = 1.0;
        mainPanel.add(tabbedPane, gbc);
        
        // actions
        setButtonActions();
        
        setContentPane(mainPanel);
        setSize(430, 705);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setVisible(true);
    }

    public void updateTrainingProgress(String msg, long current, long maximum) {
        if (msg.toLowerCase().contains("train")) {
            this.trainProgressBar.setValue((int) current);
            this.trainProgressBar.setMaximum((int)maximum);
            this.trainProgressBar.setString(msg);
        } else {
            this.valProgressBar.setValue((int)current);
            this.valProgressBar.setMaximum((int)maximum);
            this.valProgressBar.setString(msg);
        }

        this.trainProgressBar.repaint();
        this.valProgressBar.repaint();
    }

    public void updatePredictionProgress(String msg, long current, long maximum) {
        this.predProgressBar.setValue((int) current);
        this.predProgressBar.setMaximum((int) maximum);
        this.predProgressBar.setString(msg);
        this.predProgressBar.repaint();
    }

    public void reset() {
        this.trainButton.setEnabled(true);
        this.trainStopButton.setEnabled(false);
        this.trainProgressBar.setIndeterminate(false);
        this.trainProgressBar.setValue(0);
        this.trainProgressBar.setString("0%");
        this.valProgressBar.setValue(0);
        this.valProgressBar.setString("0%");

        this.predictionButton.setEnabled(true);
        this.predictionStopButton.setEnabled(false);
        this.predProgressBar.setIndeterminate(false);
        this.predProgressBar.setValue(0);
        this.predProgressBar.setString("0%");
    }

    public void setModelBMZSpecs(HashMap<String, Object> specs, String coverImagePath) {
        this.modelSpecs = specs;
        this.defaultCoverImagePath = coverImagePath;
    }

    public void enableExport() {
        this.tabbedPane.setEnabledAt(2, true);
    }

    protected Config createTrainConfig() {
        // validate the experiment name
        String experimentName = this.experimentNameField.getText();
        if (!experimentName.matches("[\\w\\- ]+")) {
            JOptionPane.showMessageDialog(
                this,
                "Invalid experiment name. It must only contain letters, numbers, underscores, dashes and spaces.",
                "Invalid Experiment Name",
                JOptionPane.ERROR_MESSAGE
            );
            return null;
        }

        Config config = new Config();
        config.experimentName = this.experimentNameField.getText();
        config.batchSize = (Integer) this.batchSizeSpin.getValue();
        config.numEpochs = (Integer) this.numEpochsSpin.getValue();
        config.numSteps = (Integer) this.numStepsSpin.getValue();
        config.useN2V2 = this.n2v2CheckBox.isSelected();
        // axes
        config.axes = this.axesCombobox.getSelectedItem().toString().toUpperCase();
        // patch size
        int[] patchSize = new int[]{
            (Integer) this.patchYXSpin.getValue(),
            (Integer) this.patchYXSpin.getValue()
        };
        if (this.patch3DCheckBox.isSelected()) {
            patchSize = new int[]{
                (Integer) this.patchZSpin.getValue(),
                (Integer) this.patchYXSpin.getValue(),
                (Integer) this.patchYXSpin.getValue()
            };
        }
        config.patchSize = patchSize;
        config.numChannels = this.numChannels;
        // config.augmentations = new String[]{};
        // train data source
        config.trainSource = this.trainDataPanel.selectedImage;
        config.fromDisk = this.trainDataPanel.fromDisk;
        if (this.trainDataPanel.fromDisk) {
            config.numChannels = null;
        }

        return config;
    }

    protected HashMap<String, Object> createPredictionConfig() {
        HashMap<String, Object> config = new HashMap<>();
        if (this.modelFromDisk) {
            config.put("checkpoint_path", this.checkpointPath);
        } else {
            config.put("checkpoint_path", null);
        }
        config.put("pred_source", this.predictionDataPanel.selectedImage);
        config.put("from_disk", this.predictionDataPanel.fromDisk);
        config.put("batch_size", this.predBatchSizeSpin.getValue());
        config.put("xy_tile_size", this.xyTileSizeSpin.getValue());
        if (this.pred3DCheckBox.isSelected()) {
            config.put("z_tile_size", this.zTileSizeSpin.getValue());
        } else {
            config.put("z_tile_size", null);
        }

        return config;
    }

    protected JPanel createTitlePanel() {
        // banner image
        ImageIcon banner = new ImageIcon(getClass().getClassLoader().getResource("banner_careamics.png"));
        int w = banner.getIconWidth();
        int h = banner.getIconHeight();
        
        // Create the title panel
        JPanel titlePanel = new JPanel();
        titlePanel.setBackground(Color.decode("#2a343d"));        
        titlePanel.setPreferredSize(new Dimension(w, h + 70));
        titlePanel.setLayout(new BoxLayout(titlePanel, BoxLayout.PAGE_AXIS));
        
        JLabel titleLabel = new JLabel(banner, SwingConstants.CENTER);
        titlePanel.add(titleLabel);
        
        // help button
        URI helpUrl = null;
        try {
            helpUrl = new URI("https://imagej.net/plugins/careamics/index");
        } catch (URISyntaxException e) {
            e.printStackTrace();
        }
        final URI documentationUrl = helpUrl;
        JButton helpButton = new JButton("❔ Help");
        helpButton.setOpaque(false);
        helpButton.setContentAreaFilled(false);
        helpButton.setBorderPainted(false);
        helpButton.setFocusPainted(false);
        helpButton.setForeground(Color.WHITE);
        helpButton.setRolloverEnabled(true);
        helpButton.getModel().addChangeListener(e -> {
            boolean over = helpButton.getModel().isRollover();
            helpButton.setFocusPainted(over);
        });
        helpButton.addActionListener(e -> {
            try {
                java.awt.Desktop.getDesktop().browse(documentationUrl);
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        });
        titlePanel.add(helpButton);

        return titlePanel;
    }

    protected JPanel createTrainingPanel() {
        JPanel basePanel = new JPanel();
        basePanel.setLayout(new GridBagLayout());
        
        this.trainDataPanel = new InputDataPanel("Data");
        JPanel configPanel = createTrainingConfigPanel();
        JPanel progressPanel = createTrainingProgressPanel();
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 5, 0);
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        gbc.weighty = 0.1;
        basePanel.add(this.trainDataPanel, gbc);
        
        gbc.insets = new Insets(0, 0, 5, 0);
        gbc.weighty = 0.8;
        gbc.gridy++;
        basePanel.add(configPanel, gbc);

        gbc.weighty = 0.1;
        gbc.gridy++;
        basePanel.add(progressPanel, gbc);
        
        return basePanel;
    }

    protected JPanel createPredictionPanel() {
        JPanel basePanel = new JPanel();
        basePanel.setLayout(new GridBagLayout());
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 0, 5, 0);
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        // gbc.weighty = 0.2;
        basePanel.add(createPredictionCheckpointPanel(), gbc);
        
        this.predictionDataPanel = new InputDataPanel("Data");
        gbc.gridy++;
        basePanel.add(this.predictionDataPanel, gbc);

        gbc.gridy++;
        basePanel.add(createPredictionConfigPanel(), gbc);

        gbc.anchor = GridBagConstraints.SOUTH;
        gbc.gridy++;
        basePanel.add(createPredictionProgressPanel(), gbc);
        
        return basePanel;
    }

    protected JPanel createExportPanel() {
        JPanel basePanel = new JPanel();
        basePanel.setLayout(new GridBagLayout());
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(0, 15, 10, 15);
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridwidth = 2;
        gbc.weightx = 0.6;
        gbc.gridx = 0;
        gbc.gridy = 0;

        JButton exportCheckpointButton = new JButton("Export as PyTorch Lightning Checkpoint");
        exportCheckpointButton.addActionListener(e -> exportModel(EXPORT_CHECKPOINT));
        gbc.gridy = 0;
        basePanel.add(exportCheckpointButton, gbc);

        JButton exportBMZButton = new JButton("Export as Bioimage.io Model");
        exportBMZButton.addActionListener(e -> exportModel(EXPORT_BMZ));
        gbc.gridy++;
        basePanel.add(exportBMZButton, gbc);

        return basePanel;
    }

    protected JPanel createTrainingConfigPanel() {
        JPanel configPanel = new JPanel();
        configPanel.setBorder(BorderFactory.createTitledBorder("Configuration"));
        configPanel.setLayout(new GridBagLayout());
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 5, 2, 5);
        gbc.weighty = 1.0;
        
        // Experiment Name
        this.experimentNameField = new JTextField("n2v");
        addField(configPanel, gbc, "Experiment Name:", this.experimentNameField, 0);
    
        // axes
        this.axesCombobox = new AxesComboBox();
        this.axesCombobox.setSelectedIndex(0);
        addField(configPanel, gbc, "Input Axes:", this.axesCombobox, 1);
    
        // YX Patch Size
        this.patchYXSpin = new JSpinner(new SpinnerNumberModel(64, 8, 998, 2));
        addField(configPanel, gbc, "XY Patch Size:", this.patchYXSpin, 2);
    
        // 3D Checkbox
        this.patch3DCheckBox = new JCheckBox("3D Patching");
        // disable Z Patch Size if 3D Patching is not selected
        this.patch3DCheckBox.addActionListener(e -> this.patchZSpin.setEnabled(this.patch3DCheckBox.isSelected()));
        addField(configPanel, gbc, null, this.patch3DCheckBox, 3);
    
        // Z Patch Size
        this.patchZSpin = new JSpinner(new SpinnerNumberModel(8, 2, 998, 2));
        this.patchZSpin.setEnabled(false);
        addField(configPanel, gbc, "Z Patch Size:", this.patchZSpin, 4);
    
        // Batch Size
        this.batchSizeSpin = new JSpinner(new SpinnerNumberModel(8, 1, 999, 1));
        addField(configPanel, gbc, "Batch Size:", this.batchSizeSpin, 5);

        // Number of Epochs
        this.numEpochsSpin = new JSpinner(new SpinnerNumberModel(30, 1, 999, 1));
        addField(configPanel, gbc, "Number of Epochs:", this.numEpochsSpin, 6);

        // Number of Steps
        this.numStepsSpin = new JSpinner(new SpinnerNumberModel(100, 1, 999, 1));
        addField(configPanel, gbc, "Number of Steps:", this.numStepsSpin, 7);

        // n2v2 checkbox
        this.n2v2CheckBox = new JCheckBox("");
        addField(configPanel, gbc, "Use N2V2:", this.n2v2CheckBox, 8);
        
        return configPanel;
    }

    protected JPanel createTrainingProgressPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new GridBagLayout());
        
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 5, 0, 5);
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        
        this.trainProgressBar = new JProgressBar(0, 100);
        this.trainProgressBar.setStringPainted(true);
        this.trainProgressBar.setMaximum(1);
        panel.add(this.trainProgressBar, gbc);
        
        gbc.insets = new Insets(0, 5, 0, 5);
        gbc.gridy++;
        this.valProgressBar = new JProgressBar(0, 100);
        this.valProgressBar.setStringPainted(true);
        this.valProgressBar.setMaximum(1);
        panel.add(this.valProgressBar, gbc);
        
        this.trainButton = new JButton("Train");
        gbc.insets = new Insets(5, 35, 0, 35);
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridwidth = 1;
        gbc.weightx = 1.0;
        gbc.gridx = 0;
        gbc.gridy++;
        panel.add(this.trainButton, gbc);
        
        this.trainStopButton = new JButton("Stop");
        this.trainStopButton.setEnabled(false);
        gbc.gridx = 1;
        panel.add(this.trainStopButton, gbc);
        
        return panel;
    }

    protected JPanel createPredictionCheckpointPanel() {
        // model checkpoint selection panel
        JPanel checkpointPanel = new JPanel(new GridBagLayout());
        checkpointPanel.setBorder(BorderFactory.createTitledBorder("Model Checkpoint"));
        
        JRadioButton useTrainedModelRButton = new JRadioButton("From Trained Model");
        useTrainedModelRButton.setSelected(true);
        JRadioButton fromDiskRButton = new JRadioButton("Load Model from Disk");
        ButtonGroup checkpointGroup = new ButtonGroup();
        checkpointGroup.add(useTrainedModelRButton);
        checkpointGroup.add(fromDiskRButton);
        // add a textfield and a button to choose the checkpoint file from disk
        JTextField checkpointField = new JTextField();
        checkpointField.setEditable(false);
        JButton browseCheckpointButton = new JButton("Load");
        browseCheckpointButton.setEnabled(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 5, 2, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.NORTH;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        checkpointPanel.add(useTrainedModelRButton, gbc);

        gbc.gridy++;
        checkpointPanel.add(fromDiskRButton, gbc);

        gbc.gridy++;
        gbc.gridwidth = 1;
        gbc.weightx = 1.0;
        checkpointPanel.add(checkpointField, gbc);
        
        gbc.gridx = 1;
        gbc.weightx = 0.0;
        checkpointPanel.add(browseCheckpointButton, gbc);
        
        //actions
        fromDiskRButton.addChangeListener(e -> {
            browseCheckpointButton.setEnabled(fromDiskRButton.isSelected());
            this.modelFromDisk = fromDiskRButton.isSelected();
        });
        
        browseCheckpointButton.addActionListener(e -> {
            JFileChooser checkpointChooser = new JFileChooser();
            checkpointChooser.setMultiSelectionEnabled(false);
            checkpointChooser.setAcceptAllFileFilterUsed(false);
            checkpointChooser.setFileFilter(
                new FileNameExtensionFilter(
                    "Model Checkpoint Files (.ckpt)",
                    "ckpt"
                )
            );
            int returnVal = checkpointChooser.showOpenDialog(this);
            if (returnVal == JFileChooser.APPROVE_OPTION) {
                this.checkpointPath = checkpointChooser.getSelectedFile().getAbsolutePath();
                checkpointField.setText(this.checkpointPath);
            }
        });

        return checkpointPanel;
    }

    protected JPanel createPredictionConfigPanel() {
        JPanel configPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        configPanel.setBorder(BorderFactory.createTitledBorder("Configuration"));
        
        // tile prediction checkbox
        this.tilingCheckBox = new JCheckBox("Tile Prediction");
        this.tilingCheckBox.setSelected(true);
        gbc.insets = new Insets(2, 5, 2, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.0;
        configPanel.add(tilingCheckBox, gbc);
        
        // XY tile size
        // gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(2,12, 2, 5);
        gbc.gridwidth = 2;
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.weightx = 0.2;
        configPanel.add(
            new JLabel("XY Tile Size:", SwingConstants.LEFT),
            gbc
        );
        this.xyTileSizeSpin = new JSpinner(
            new SpinnerNumberModel(128, 4, Integer.MAX_VALUE, 2)
        );
        gbc.gridx = 1;
        gbc.weightx = 0.8;
        configPanel.add(this.xyTileSizeSpin, gbc);
        
        // Z tile size
        this.pred3DCheckBox = new JCheckBox("3D Prediction");
        gbc.gridx = 1;
        gbc.gridy++;
        gbc.gridwidth = 2;
        gbc.weightx = 0.2;
        configPanel.add(this.pred3DCheckBox, gbc);
        
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.weightx = 0.2;
        configPanel.add(
            new JLabel("Z Tile Size:", SwingConstants.LEFT),
            gbc
        );
        this.zTileSizeSpin = new JSpinner(
            new SpinnerNumberModel(8, 2, Integer.MAX_VALUE, 2)
        );
        this.zTileSizeSpin.setEnabled(false);
        gbc.gridx = 1;
        gbc.weightx = 0.8;
        configPanel.add(this.zTileSizeSpin, gbc);

        // batch size
        gbc.gridx = 0;
        gbc.gridy++;
        gbc.weightx = 0.2;
        configPanel.add(
            new JLabel("Batch Size:", SwingConstants.LEFT),
            gbc
        );
        this.predBatchSizeSpin = new JSpinner(
            new SpinnerNumberModel(1, 1, Integer.MAX_VALUE, 1)
        );
        gbc.gridx = 1;
        gbc.weightx = 0.8;
        configPanel.add(this.predBatchSizeSpin, gbc);
        
        // actions
        this.pred3DCheckBox.addActionListener(
            e -> {this.zTileSizeSpin.setEnabled(this.pred3DCheckBox.isSelected());}
        );
        this.tilingCheckBox.addActionListener(
            e -> {
                this.xyTileSizeSpin.setEnabled(this.tilingCheckBox.isSelected());
                this.pred3DCheckBox.setEnabled(this.tilingCheckBox.isSelected());
                this.zTileSizeSpin.setEnabled(this.tilingCheckBox.isSelected() && this.pred3DCheckBox.isSelected());
            }
        );

        return configPanel;
    }

    protected JPanel createPredictionProgressPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        // panel.setBorder(BorderFactory.createTitledBorder("Configuration"));
        gbc.insets = new Insets(2, 5, 5, 5);
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.gridx = 0;
        gbc.gridy = 0;

        this.predProgressBar = new JProgressBar();
        this.predProgressBar.setStringPainted(true);
        panel.add(this.predProgressBar, gbc);

        this.predictionButton = new JButton("Predict");
        gbc.insets = new Insets(5, 35, 0, 35);
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridwidth = 1;
        gbc.gridx = 0;
        gbc.gridy++;
        panel.add(this.predictionButton, gbc);

        this.predictionStopButton = new JButton("Stop");
        gbc.gridx++;
        panel.add(this.predictionStopButton, gbc);

        return panel;
    }

    private void setButtonActions() {
        // train
        this.trainButton.addActionListener(e -> {
            this.config = createTrainConfig();
            if (this.config == null) {
                return;
            }
            this.trainButton.setEnabled(false);
            this.trainStopButton.setEnabled(true);
            tabbedPane.setEnabledAt(2, false);
            // dispatch the config event
            this.firePropertyChange(START_TRAINING, null, this.config);
        });
        
        this.trainStopButton.addActionListener(e -> {
            this.trainStopButton.setEnabled(false);
            this.trainProgressBar.setIndeterminate(true);
            this.trainProgressBar.setString("Stopping...");
            
            this.firePropertyChange(CANCEL_REQUESTED, null, null);
        });
        
        this.trainDataPanel.addPropertyChangeListener(evt -> {
            if (evt.getPropertyName() == InputDataPanel.IMAGE_SELECTED) {
                selectedImageChanged((String) evt.getNewValue());
            
            } else if (evt.getPropertyName() == InputDataPanel.FROM_DISK) {
                if ((Boolean) evt.getNewValue()) {
                    fromDiskSelected();
                }
            }
        });

        // prediction
        this.predictionButton.addActionListener(e -> {
            this.predictionButton.setEnabled(false);
            this.predictionStopButton.setEnabled(true);
            
            HashMap<String, Object> predConfig = createPredictionConfig();
            this.firePropertyChange(START_PREDICTION, null, predConfig);
        });

        this.predictionStopButton.addActionListener(e -> {
            this.predictionStopButton.setEnabled(false);
            this.predProgressBar.setIndeterminate(true);
            this.predProgressBar.setString("Stopping...");
            
            this.firePropertyChange(CANCEL_REQUESTED, null, null);
        });
    }

    private void addField(JPanel panel, GridBagConstraints gbc, String label, JComponent field, int row) {
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.1;
        if (label != null) {
            panel.add(new JLabel(label, SwingConstants.RIGHT), gbc);
        }
        
        gbc.anchor = GridBagConstraints.EAST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 0.8;
        gbc.gridx = 1;
        panel.add(field, gbc);
    }

    private void selectedImageChanged(String imgName) {
        this.imgName = imgName;
        ImagePlus imgp = WindowManager.getImage(imgName);
        if (imgp == null) {
            return;
        }
        // width, height, nChannels, nSlices, nFrames
        int[] dims = imgp.getDimensions();
        this.numChannels = dims[2];
        this.numSlices = dims[3];
        this.numFrames = dims[4];
        if (this.logger != null) {
            this.logger.info("Selected image dimensions: " + Arrays.toString(dims));
        } else {
            System.out.println("Selected image dimensions: " + Arrays.toString(dims));
        }

        String ex_name = imgName == null ? "n2v" : getImageStemName(imgName) + "_n2v";
        this.experimentNameField.setText(ex_name);

        // axes
        String extraAxes = "";
        if (this.numChannels != null && this.numChannels > 1) {
            extraAxes += "C";
        }
        if (this.numSlices != null && this.numSlices > 1) {
            extraAxes += "Z";
        }
        if (this.numFrames != null && this.numFrames > 1) {
            extraAxes += "T";
        }
        this.axesCombobox.setSelectedItem("XY" + extraAxes);
    }

    private void fromDiskSelected() {
        this.imgName = null;
        this.numChannels = null;
        this.numSlices = null;
        this.numFrames = null;
        this.experimentNameField.setText("n2v");
        this.axesCombobox.setSelectedIndex(0);
    }

    private String getImageStemName(String imgName) {
        // drop the file extension from the image name if it exists
        if (imgName.contains(".")) {
            return imgName.substring(0, imgName.lastIndexOf("."));
        }
        return imgName;
    }

    private void exportModel(String exportType) {
        // get the destination path for the export
        String description = "PyTorch Lightning Checkpoint (*.ckpt)";
        String extension = "ckpt";
        if (exportType == EXPORT_BMZ) {
            description = "Bioimage.io Model (*.zip)";
            extension = "zip";
        }
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select Export Location");
        fileChooser.setAcceptAllFileFilterUsed(false);
        fileChooser.setFileFilter(
            new FileNameExtensionFilter(description, extension)
        );
        // show the save dialog
        int userSelection = fileChooser.showSaveDialog(this);
        if (userSelection == JFileChooser.APPROVE_OPTION) {
            String exportPath = fileChooser.getSelectedFile().getAbsolutePath();
            if (!exportPath.endsWith(extension)) {
                exportPath += "." + extension;
            }

            HashMap<String, Object> exportData = new HashMap<>();
            exportData.put("export_type", exportType);
            exportData.put("export_path", exportPath);
            
            if (exportType == EXPORT_BMZ) {
                // show the bmz specification dialog
                ExportDialog exportDialog = new ExportDialog(this, defaultCoverImagePath, modelSpecs);
                exportDialog.addPropertyChangeListener(evt -> {
                    // update export data with bmz dialog results
                    exportData.putAll((HashMap<String, Object>) evt.getNewValue());
                    firePropertyChange(
                        EXPORT_MODEL,
                        null,
                        exportData
                    );
                });
                exportDialog.setVisible(true);
            
            } else {
                // export the model as a PyTorch Lightning checkpoint
                firePropertyChange(
                    EXPORT_MODEL,
                    null,
                    exportData
                );
                }
            }
        
    }
}
