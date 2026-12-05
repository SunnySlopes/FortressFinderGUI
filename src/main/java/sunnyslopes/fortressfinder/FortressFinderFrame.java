package sunnyslopes.fortressfinder;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.Locale;
import java.util.ResourceBundle;
import java.text.MessageFormat;

public class FortressFinderFrame extends JFrame {
    // ResourceBundle for internationalization
    private ResourceBundle messages;
    // 默认值 - 单种子搜索（块坐标）
    private static final int DEFAULT_MIN_X = -16384;
    private static final int DEFAULT_MAX_X = 16383;
    private static final int DEFAULT_MIN_Z = -16384;
    private static final int DEFAULT_MAX_Z = 16383;
    // 默认值 - 世界边界（块坐标）
    private static final int BOUNDARY_MIN_X = -3750000;
    private static final int BOUNDARY_MAX_X = 3750000;
    private static final int BOUNDARY_MIN_Z = -3750000;
    private static final int BOUNDARY_MAX_Z = 3750000;
    /** Square side matching overworld border (min..max inclusive). */
    private static final int BOUNDARY_SQUARE_SIDE = BOUNDARY_MAX_X - BOUNDARY_MIN_X + 1;
    private static final int EX_BOUNDARY_MIN_X = -4000000;
    private static final int EX_BOUNDARY_MAX_X = 4000000;
    private static final int EX_BOUNDARY_MIN_Z = -4000000;
    private static final int EX_BOUNDARY_MAX_Z = 4000000;
    private static final int REAL_BOUNDARY_MIN_X = -30000000;
    private static final int REAL_BOUNDARY_MAX_X = 30000000;
    private static final int REAL_BOUNDARY_MIN_Z = -30000000;
    private static final int REAL_BOUNDARY_MAX_Z = 30000000;
    // 默认值 - 从种子列表搜索（块坐标）
    private static final int DEFAULT_LIST_MIN_X = -1024;
    private static final int DEFAULT_LIST_MAX_X = 1023;
    private static final int DEFAULT_LIST_MIN_Z = -1024;
    private static final int DEFAULT_LIST_MAX_Z = 1023;

    private static final int DEFAULT_SPAN_EDGE = 240;
    private static final int SPAN_EDGE_MIN = 0;
    private static final int SPAN_EDGE_MAX = 260;
    /** Default / clamp for spanY (maxY−minY; height keeps legacy exclusive-diff). */
    private static final int DEFAULT_SPAN_HEIGHT = 16;
    private static final int SPAN_HEIGHT_MIN = 16;
    private static final int SPAN_HEIGHT_MAX = 40;
    private static final int DEFAULT_SQUARE_SIDE = DEFAULT_MAX_X - DEFAULT_MIN_X + 1;
    private static final int DEFAULT_LIST_SQUARE_SIDE = DEFAULT_LIST_MAX_X - DEFAULT_LIST_MIN_X + 1;
    /**
     * Newest → oldest. 1.18~26.3+ is one generation group searched with the
     * 26.3 map; 1.16~1.17 is a separate group searched with the 1.17 map.
     */
    private static final String[] MC_VERSION_LABEL_KEYS = {
            "mc.1_18_plus", "mc.1_16_1_17"
    };
    private static final int[] MC_VERSION_CODES = {
            FortressFinderBridge.MC_26_3,
            FortressFinderBridge.MC_1_17
    };
    private static final int DEFAULT_MC_INDEX = 0;

    // 单种子搜索相关组件
    private JLabel searchSeedLabel;
    private JLabel searchThreadCountLabel;
    private JLabel searchModeLabel;
    private JLabel searchCrossFilterLabel;
    private JLabel searchMinLongLabel;
    private JLabel searchMinShortLabel;
    private JLabel searchMinHeightLabel;
    private JLabel searchMcVersionLabel;
    private JLabel searchMinXLabel;
    private JLabel searchMaxXLabel;
    private JLabel searchMinZLabel;
    private JLabel searchMaxZLabel;
    private JLabel searchLanguageLabel;
    private JTextField searchSeedField;
    private JTextField searchThreadCountField;
    private JComboBox<String> searchModeCombo;
    private JComboBox<String> searchCrossFilterCombo;
    private JCheckBox searchSkipBiomeCheck;
    private JTextField searchMinLongField;
    private JTextField searchMinShortField;
    private JTextField searchMinHeightField;
    private JComboBox<String> searchMcVersionCombo;
    private JTextField minXField;
    private JTextField maxXField;
    private JTextField minZField;
    private JTextField maxZField;
    private JCheckBox searchSquareAreaCheck;
    private JTextField searchSquareSideField;
    private JComboBox<String> languageComboBox;
    private JButton searchStartButton;
    private JButton searchPauseButton;
    private JButton searchStopButton;
    private JButton searchResetButton;
    private BoundaryButtonRefs searchBoundaryButtons;
    private JButton searchExportButton;
    private JButton searchSortButton;
    private JProgressBar searchProgressBar;
    private JLabel searchElapsedTimeLabel;
    private JLabel searchRemainingTimeLabel;
    private JLabel searchCreditLabel;
    private JPanel searchRightPanel;
    private JTextArea searchResultArea;
    private JLabel listSearchCreditLabel;
    private JPanel listSearchRightPanel;
    private FortressSearchRunner fortressRunner;
    private volatile boolean isSearchRunning = false;
    private volatile boolean isSearchPaused = false;
    private long lastSearchSeed = 0;
    private int lastSearchMinX = 0;
    private int lastSearchMaxX = 0;
    private int lastSearchMinZ = 0;
    private int lastSearchMaxZ = 0;
    private int lastSearchMode = FortressFinderBridge.MODE_SPAN;
    private int lastSearchMc = FortressFinderBridge.MC_26_3;
    private int lastSearchCrossFilter = FortressFinderBridge.CROSS_FILTER_ALL;
    private boolean lastSearchSkipBiome = false;
    private int lastSearchMinLong = DEFAULT_SPAN_EDGE;
    private int lastSearchMinShort = DEFAULT_SPAN_EDGE;
    private int lastSearchMinHeight = DEFAULT_SPAN_HEIGHT;
    private int lastSearchThreadCount = 0;
    /**
     * Monotonic token: increment before clearing single-seed results, again on stop/done so any
     * invokeLater from a previous run sees token mismatch and does not append (fixes stale lines after new search).
     */
    private final AtomicLong singleSearchResultToken = new AtomicLong(0);
    private final AtomicLong listSearchResultToken = new AtomicLong(0);

    // 从种子列表搜索相关组件
    private JButton listSearchSeedFileButton;
    private JLabel listSearchSeedFileLabel;
    private JLabel listSearchSeedFileTitleLabel;
    private JLabel listSearchThreadCountLabel;
    private JLabel listSearchModeLabel;
    private JLabel listSearchCrossFilterLabel;
    private JLabel listSearchMinLongLabel;
    private JLabel listSearchMinShortLabel;
    private JLabel listSearchMinHeightLabel;
    private JLabel listSearchMcVersionLabel;
    private JLabel listSearchMinXLabel;
    private JLabel listSearchMaxXLabel;
    private JLabel listSearchMinZLabel;
    private JLabel listSearchMaxZLabel;
    private File selectedSeedFile;
    private JTextField listSearchThreadCountField;
    private JComboBox<String> listSearchModeCombo;
    private JComboBox<String> listCrossFilterCombo;
    private JCheckBox listSkipBiomeCheck;
    private JTextField listMinLongField;
    private JTextField listMinShortField;
    private JTextField listMinHeightField;
    private JComboBox<String> listMcVersionCombo;
    private JTextField listMinXField;
    private JTextField listMaxXField;
    private JTextField listMinZField;
    private JTextField listMaxZField;
    private JCheckBox listSquareAreaCheck;
    private JTextField listSquareSideField;
    private JButton listSearchStartButton;
    private JButton listSearchPauseButton;
    private JButton listSearchStopButton;
    private JButton listSearchResetButton;
    private BoundaryButtonRefs listBoundaryButtons;
    private JButton listSearchExportButton;
    private JButton listSearchExportSeedListButton;
    private JButton listSortByShapeButton;
    private JButton listSortByDistanceButton;
    private JProgressBar listSearchProgressBar;
    private JLabel listSearchElapsedTimeLabel;
    private JLabel listSearchRemainingTimeLabel;
    private JTextArea listSearchResultArea;
    private FortressSearchRunner listFortressRunner;
    private volatile boolean isListSearchRunning = false;
    private volatile boolean isListSearchPaused = false;
    private volatile int listSearchCompletedSeedsCount = 0;
    /**
     * Per-seed watchdog: abort native search if a single seed exceeds this duration.
     */
    private static final long LIST_SEED_MAX_MS = 60L * 60 * 1000;
    private int lastListSearchMinX = 0;
    private int lastListSearchMaxX = 0;
    private int lastListSearchMinZ = 0;
    private int lastListSearchMaxZ = 0;
    private int lastListSearchMode = FortressFinderBridge.MODE_SPAN;
    private int lastListSearchMc = FortressFinderBridge.MC_26_3;
    private int lastListSearchCrossFilter = FortressFinderBridge.CROSS_FILTER_ALL;
    private boolean lastListSearchSkipBiome = false;
    private int lastListSearchMinLong = DEFAULT_SPAN_EDGE;
    private int lastListSearchMinShort = DEFAULT_SPAN_EDGE;
    private int lastListSearchMinHeight = DEFAULT_SPAN_HEIGHT;
    private int lastListSearchThreadCount = 0;
    // 存储每个种子的结果
    private final Map<Long, List<String>> seedResults = new ConcurrentHashMap<>();

    // 加载的字体
    private Font loadedFont = null;
    // 当前语言Locale
    private Locale currentLocale;

    public FortressFinderFrame() {
        // 初始化ResourceBundle，根据系统语言选择
        Locale systemLocale = Locale.getDefault();
        // 如果系统语言是中文（zh-cn、zh-hk、zh-tw），使用中文资源，否则使用英文
        if (systemLocale.getLanguage().equals("zh")) {
            String country = systemLocale.getCountry().toLowerCase();
            if (country.equals("cn") || country.equals("hk") || country.equals("tw")) {
                currentLocale = new Locale("zh", "CN");
            } else {
                currentLocale = new Locale("en", "US");
            }
        } else {
            currentLocale = new Locale("en", "US");
        }
        try {
            messages = ResourceBundle.getBundle("messages", currentLocale);
        } catch (Exception e) {
            // 如果加载失败，使用默认的英文
            currentLocale = new Locale("en", "US");
            messages = ResourceBundle.getBundle("messages", currentLocale);
        }

        setTitle(getString("window.title"));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // 设置窗口图标
        setWindowIcon();

        // 设置中文字体
        setChineseFont();

        // 创建标签页
        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab(getString("tab.singleSeedSearch"), createSingleSeedSearchPanel());
        tabbedPane.addTab(getString("tab.listSearch"), createListSearchPanel());
        add(tabbedPane, BorderLayout.CENTER);

        pack();
        setSize(1500, 1000);
        setLocationRelativeTo(null);
    }

    /**
     * Credit 区域补充说明（不含内存估算与阶段列表）
     */
    private String buildCreditMemoryPhaseHtml() {
        return getString("hint.outputHint");
    }

    /**
     * 获取合并后的 credit 文本
     */
    private String buildCreditText() {
        return getString("credit.text", buildCreditMemoryPhaseHtml());
    }

    /**
     * 获取本地化字符串
     */
    private String getString(String key) {
        try {
            return messages.getString(key);
        } catch (Exception e) {
            return key; // 如果找不到，返回key本身
        }
    }

    /**
     * 获取格式化字符串
     */
    private String getString(String key, Object... args) {
        try {
            return MessageFormat.format(messages.getString(key), args);
        } catch (Exception e) {
            return key; // 如果找不到，返回key本身
        }
    }

    // 创建单种子搜索面板
    private JPanel createSingleSeedSearchPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 左侧：输入和进度
        JPanel leftPanel = new JPanel(new BorderLayout());

        // 输入区域
        JPanel inputPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Seed 输入
        gbc.gridx = 0;
        gbc.gridy = 0;
        searchSeedLabel = new JLabel(getString("label.seed"));
        searchSeedLabel.setFont(getLoadedFont());
        inputPanel.add(searchSeedLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchSeedField = new JTextField("", 20);
        // 添加输入验证，非整数时提示
        searchSeedField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(searchSeedField, getString("label.seed").replace(":", ""));
            }
        });
        inputPanel.add(searchSeedField, gbc);

        // Thread Count 输入
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchThreadCountLabel = new JLabel(getString("label.threadCount"));
        searchThreadCountLabel.setFont(getLoadedFont());
        inputPanel.add(searchThreadCountLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        searchThreadCountField = new JTextField(String.valueOf(Runtime.getRuntime().availableProcessors()), 20);
        // 添加输入验证，非整数时提示
        searchThreadCountField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(searchThreadCountField, getString("label.threadCount").replace(":", ""));
            }
        });
        inputPanel.add(searchThreadCountField, gbc);

        int row = 2;
        searchModeLabel = new JLabel(getString("label.searchMode"));
        searchModeLabel.setFont(getLoadedFont());
        addLabelFieldRow(inputPanel, gbc, row++, searchModeLabel, searchModeCombo = createSearchModeCombo());

        searchCrossFilterLabel = new JLabel(getString("label.crossFilter"));
        searchCrossFilterLabel.setFont(getLoadedFont());
        addLabelFieldRow(inputPanel, gbc, row++, searchCrossFilterLabel, searchCrossFilterCombo = createCrossFilterCombo());

        searchSkipBiomeCheck = new JCheckBox(getString("label.skipBiomeFilter"));
        searchSkipBiomeCheck.setFont(getLoadedFont());
        searchSkipBiomeCheck.setSelected(false);
        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        inputPanel.add(searchSkipBiomeCheck, gbc);
        gbc.gridwidth = 1;

        searchMinLongLabel = new JLabel(getString("label.minLong"));
        searchMinLongLabel.setFont(getLoadedFont());
        searchMinLongField = new JTextField(String.valueOf(DEFAULT_SPAN_EDGE), 20);
        searchMinLongField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                clampSpanEdgeField(searchMinLongField);
            }
        });
        addLabelFieldRow(inputPanel, gbc, row++, searchMinLongLabel, searchMinLongField);

        searchMinShortLabel = new JLabel(getString("label.minShort"));
        searchMinShortLabel.setFont(getLoadedFont());
        searchMinShortField = new JTextField(String.valueOf(DEFAULT_SPAN_EDGE), 20);
        searchMinShortField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                clampSpanEdgeField(searchMinShortField);
            }
        });
        addLabelFieldRow(inputPanel, gbc, row++, searchMinShortLabel, searchMinShortField);

        searchMinHeightLabel = new JLabel(getString("label.minHeight"));
        searchMinHeightLabel.setFont(getLoadedFont());
        searchMinHeightField = new JTextField(String.valueOf(DEFAULT_SPAN_HEIGHT), 20);
        searchMinHeightField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                clampSpanHeightField(searchMinHeightField);
            }
        });
        addLabelFieldRow(inputPanel, gbc, row++, searchMinHeightLabel, searchMinHeightField);

        searchMcVersionLabel = new JLabel(getString("label.mcVersion"));
        searchMcVersionLabel.setFont(getLoadedFont());
        addLabelFieldRow(inputPanel, gbc, row++, searchMcVersionLabel, searchMcVersionCombo = createMcVersionCombo());
        searchModeCombo.addActionListener(e -> {
            if (searchModeCombo.isEnabled()) {
                applyModeDependentControls(searchModeCombo, searchCrossFilterCombo, searchSkipBiomeCheck,
                        searchMinLongField, searchMinShortField, searchMinHeightField, true);
            }
        });
        applyModeDependentControls(searchModeCombo, searchCrossFilterCombo, searchSkipBiomeCheck,
                searchMinLongField, searchMinShortField, searchMinHeightField, true);

        // MinX 输入
        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchMinXLabel = new JLabel(getString("label.minX"));
        searchMinXLabel.setFont(getLoadedFont());
        inputPanel.add(searchMinXLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        minXField = new JTextField(String.valueOf(DEFAULT_MIN_X), 20);
        // 添加输入验证，非整数时提示
        minXField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(minXField, getString("label.minX").replace(":", ""));
            }
        });
        inputPanel.add(minXField, gbc);

        // MaxX 输入
        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchMaxXLabel = new JLabel(getString("label.maxX"));
        searchMaxXLabel.setFont(getLoadedFont());
        inputPanel.add(searchMaxXLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        maxXField = new JTextField(String.valueOf(DEFAULT_MAX_X), 20);
        maxXField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(maxXField, getString("label.maxX").replace(":", ""));
            }
        });
        inputPanel.add(maxXField, gbc);

        // MinZ 输入
        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchMinZLabel = new JLabel(getString("label.minZ"));
        searchMinZLabel.setFont(getLoadedFont());
        inputPanel.add(searchMinZLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        minZField = new JTextField(String.valueOf(DEFAULT_MIN_Z), 20);
        minZField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(minZField, getString("label.minZ").replace(":", ""));
            }
        });
        inputPanel.add(minZField, gbc);

        // MaxZ 输入
        gbc.gridx = 0;
        gbc.gridy = row++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchMaxZLabel = new JLabel(getString("label.maxZ"));
        searchMaxZLabel.setFont(getLoadedFont());
        inputPanel.add(searchMaxZLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        maxZField = new JTextField(String.valueOf(DEFAULT_MAX_Z), 20);
        maxZField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(maxZField, getString("label.maxZ").replace(":", ""));
            }
        });
        inputPanel.add(maxZField, gbc);

        searchSquareAreaCheck = new JCheckBox(getString("label.squareSide"));
        searchSquareAreaCheck.setFont(getLoadedFont());
        searchSquareAreaCheck.setSelected(true);
        searchSquareSideField = new JTextField(String.valueOf(DEFAULT_SQUARE_SIDE), 20);
        searchSquareSideField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                if (searchSquareAreaCheck.isSelected()) {
                    applySquareSideToCoords(searchSquareSideField, minXField, maxXField, minZField, maxZField,
                            DEFAULT_SQUARE_SIDE);
                }
            }
        });
        addLabelFieldRow(inputPanel, gbc, row++, searchSquareAreaCheck, searchSquareSideField);
        searchSquareAreaCheck.addActionListener(e ->
                applySquareAreaUiState(searchSquareAreaCheck, searchSquareSideField,
                        minXField, maxXField, minZField, maxZField, true, DEFAULT_SQUARE_SIDE));
        applySquareAreaUiState(searchSquareAreaCheck, searchSquareSideField,
                minXField, maxXField, minZField, maxZField, true, DEFAULT_SQUARE_SIDE);

        // 语言选择下拉框
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        searchLanguageLabel = new JLabel(getString("label.language"));
        searchLanguageLabel.setFont(getLoadedFont());
        inputPanel.add(searchLanguageLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        String[] languageOptions = {"Chinese", "English"};
        languageComboBox = new JComboBox<>(languageOptions);
        // 根据当前语言设置默认选项
        if (currentLocale.getLanguage().equals("zh")) {
            languageComboBox.setSelectedIndex(0);
        } else {
            languageComboBox.setSelectedIndex(1);
        }
        languageComboBox.addActionListener(e -> changeLanguage());
        inputPanel.add(languageComboBox, gbc);

        searchStartButton = new JButton(getString("button.startSearch"));
        searchPauseButton = new JButton(getString("button.pause"));
        searchStopButton = new JButton(getString("button.stop"));
        searchResetButton = new JButton(getString("button.reset"));
        searchPauseButton.setEnabled(false);
        searchStopButton.setEnabled(false);
        searchBoundaryButtons = createBoundaryButtons(minXField, maxXField, minZField, maxZField,
                () -> checkSquareAreaDefaults(searchSquareAreaCheck, searchSquareSideField,
                        minXField, maxXField, minZField, maxZField, BOUNDARY_SQUARE_SIDE, true),
                () -> uncheckSquareArea(searchSquareAreaCheck, searchSquareSideField,
                        minXField, maxXField, minZField, maxZField, true));

        // Static credit text
        JPanel creditPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        creditPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        searchCreditLabel = new JLabel(buildCreditText());
        searchCreditLabel.setFont(getLoadedFont()); // 使用加载的字体
        creditPanel.add(searchCreditLabel);

        JPanel searchButtonPanel = createThreeRowSearchButtonPanel(
                searchStartButton, searchPauseButton, searchStopButton, searchResetButton, searchBoundaryButtons);

        // 进度区域
        JPanel progressPanel = new JPanel(new GridBagLayout());
        GridBagConstraints pgc = new GridBagConstraints();
        pgc.insets = new Insets(5, 5, 5, 5);
        pgc.anchor = GridBagConstraints.WEST;
        pgc.fill = GridBagConstraints.HORIZONTAL;
        pgc.weightx = 1.0;

        pgc.gridx = 0;
        pgc.gridy = 0;
        pgc.gridwidth = 2;
        searchProgressBar = new JProgressBar(0, 100);
        searchProgressBar.setStringPainted(true);
        searchProgressBar.setString(getString("progress.format", 0, 0, 0.0));
        progressPanel.add(searchProgressBar, pgc);

        pgc.gridwidth = 1;
        pgc.gridy = 1;
        searchElapsedTimeLabel = new JLabel(getString("elapsedTime", formatTime(0)));
        progressPanel.add(searchElapsedTimeLabel, pgc);

        pgc.gridy = 3;
        searchRemainingTimeLabel = new JLabel(getString("remainingTime.calculating"));
        progressPanel.add(searchRemainingTimeLabel, pgc);

        leftPanel.add(inputPanel, BorderLayout.NORTH);
        leftPanel.add(creditPanel, BorderLayout.CENTER);

        JPanel leftBottomPanel = new JPanel(new BorderLayout());
        leftBottomPanel.add(searchButtonPanel, BorderLayout.NORTH);
        leftBottomPanel.add(progressPanel, BorderLayout.CENTER);

        JPanel leftContainer = new JPanel(new BorderLayout());
        leftContainer.add(leftPanel, BorderLayout.CENTER);
        leftContainer.add(leftBottomPanel, BorderLayout.SOUTH);

        // 右侧：结果显示
        searchRightPanel = new JPanel(new BorderLayout());
        searchRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.border")));
        searchResultArea = new JTextArea();
        searchResultArea.setEditable(false);
        searchResultArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(searchResultArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        JPanel exportSortPanel = new JPanel(new FlowLayout());
        searchExportButton = new JButton(getString("button.export"));
        searchExportButton.addActionListener(e -> exportSearchResults());
        searchSortButton = new JButton(getString("button.sort"));
        searchSortButton.addActionListener(e -> sortSearchResults());
        exportSortPanel.add(searchExportButton);
        exportSortPanel.add(searchSortButton);
        searchRightPanel.add(scrollPane, BorderLayout.CENTER);
        searchRightPanel.add(exportSortPanel, BorderLayout.SOUTH);

        // 使用 JSplitPane 分割
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftContainer, searchRightPanel);
        splitPane.setDividerLocation(600);
        splitPane.setResizeWeight(0.5);

        mainPanel.add(splitPane, BorderLayout.CENTER);

        // 添加事件监听
        searchStartButton.addActionListener(e -> startSearch());
        searchPauseButton.addActionListener(e -> toggleSearchPause());
        searchStopButton.addActionListener(e -> stopSearch());
        searchResetButton.addActionListener(e -> resetSearchToDefaults());

        // 添加输入字段监听，检测参数变化
        addSearchParameterListeners();

        return mainPanel;
    }


    // 添加搜索参数监听器，检测参数变化（不包括线程数）
    private void addSearchParameterListeners() {
        if (searchSkipBiomeCheck != null) {
            searchSkipBiomeCheck.addActionListener(e -> checkSearchParameterChange());
        }
        // 种子变化监听（在已有监听器基础上添加检查）
        searchSeedField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });

        // 最低河流面积/占比：仅 focusLost 时联动，避免输入时被覆盖

        // 坐标变化监听
        minXField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });
        maxXField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });
        minZField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });
        maxZField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkSearchParameterChange();
            }
        });
    }

    // 检查搜索参数是否变化
    private void checkSearchParameterChange() {
        if (isSearchRunning && !isSearchPaused) {
            return; // 运行中且未暂停，不检查
        }

        if (!isSearchPaused) {
            return; // 未暂停，不检查
        }

        try {
            String seedText = searchSeedField.getText().trim();
            if (seedText.isEmpty()) {
                return;
            }
            long seed = Long.parseLong(seedText);
            int minX = Integer.parseInt(minXField.getText().trim());
            int maxX = Integer.parseInt(maxXField.getText().trim());
            int minZ = Integer.parseInt(minZField.getText().trim());
            int maxZ = Integer.parseInt(maxZField.getText().trim());
            int mode = getModeFromCombo(searchModeCombo);
            int mc = getMcFromCombo(searchMcVersionCombo);
            int crossFilter = getCrossFilterFromCombo(searchCrossFilterCombo);
            boolean skipBiome = searchSkipBiomeCheck != null && searchSkipBiomeCheck.isSelected();
            int minLong = parseSpanEdge(searchMinLongField);
            int minShort = parseSpanEdge(searchMinShortField);
            int minHeight = parseSpanHeight(searchMinHeightField);

            if (seed != lastSearchSeed || minX != lastSearchMinX ||
                    maxX != lastSearchMaxX || minZ != lastSearchMinZ || maxZ != lastSearchMaxZ ||
                    mode != lastSearchMode || mc != lastSearchMc || crossFilter != lastSearchCrossFilter ||
                    skipBiome != lastSearchSkipBiome ||
                    minLong != lastSearchMinLong || minShort != lastSearchMinShort
                    || minHeight != lastSearchMinHeight) {
                if (fortressRunner != null) {
                    fortressRunner.stop();
                }
                isSearchRunning = false;
                isSearchPaused = false;
                searchStartButton.setEnabled(true);
                searchPauseButton.setEnabled(false);
                searchPauseButton.setText(getString("button.pause"));
                searchStopButton.setEnabled(false);
                searchResetButton.setEnabled(true);
                searchSeedField.setEnabled(true);
                searchThreadCountField.setEnabled(true);
                setSearchParamControlsEnabled(true);
                applySquareAreaUiState(searchSquareAreaCheck, searchSquareSideField,
                        minXField, maxXField, minZField, maxZField, true, DEFAULT_SQUARE_SIDE);
                if (searchSquareAreaCheck != null) searchSquareAreaCheck.setEnabled(true);
                if (languageComboBox != null) {
                    languageComboBox.setEnabled(true);
                }
                searchResultArea.setText("");
                searchProgressBar.setIndeterminate(false);
                searchProgressBar.setValue(0);
                searchProgressBar.setString(getString("progress.format", 0, 0, 0.0));
                searchRemainingTimeLabel.setText(getString("remainingTime.reset"));
            }
        } catch (NumberFormatException e) {
            // 忽略无效输入
        }
    }


    private void addDocumentChangeListener(javax.swing.text.Document doc, Runnable onChange) {
        doc.addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                onChange.run();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                onChange.run();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                onChange.run();
            }
        });
    }

    private void refreshComboItems(JComboBox<String> combo, String[] items) {
        if (combo == null) return;
        int sel = combo.getSelectedIndex();
        combo.removeAllItems();
        for (String item : items) {
            combo.addItem(item);
        }
        if (sel >= 0 && sel < items.length) {
            combo.setSelectedIndex(sel);
        }
    }

    // 验证整数输入
    private void validateIntegerInput(JTextField field, String fieldName) {
        String text = field.getText().trim();
        if (text.isEmpty()) {
            return; // 空值不验证，会在开始运行时验证
        }
        try {
            // 尝试解析为double，检查是否为整数
            double value = Double.parseDouble(text);
            if (value != Math.floor(value)) {
                JOptionPane.showMessageDialog(this, getString("validation.integerRequired", fieldName), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                field.requestFocus();
            }
        } catch (NumberFormatException e) {
            // 不是数字，会在开始运行时验证
        }
    }

    private void addLabelFieldRow(JPanel panel, GridBagConstraints gbc, int row, JComponent label, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        panel.add(label, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        panel.add(field, gbc);
    }

    private JComboBox<String> createSearchModeCombo() {
        JComboBox<String> combo = new JComboBox<>(new String[]{
                getString("mode.span"), getString("mode.cross")
        });
        combo.setSelectedIndex(0);
        return combo;
    }

    private JComboBox<String> createCrossFilterCombo() {
        JComboBox<String> combo = new JComboBox<>(new String[]{
                getString("filter.double"), getString("filter.triple"), getString("filter.quad")
        });
        combo.setSelectedIndex(0);
        return combo;
    }

    private String[] mcVersionLabels() {
        String[] labels = new String[MC_VERSION_LABEL_KEYS.length];
        for (int i = 0; i < MC_VERSION_LABEL_KEYS.length; i++) {
            labels[i] = getString(MC_VERSION_LABEL_KEYS[i]);
        }
        return labels;
    }

    private JComboBox<String> createMcVersionCombo() {
        JComboBox<String> combo = new JComboBox<>(mcVersionLabels());
        combo.setSelectedIndex(DEFAULT_MC_INDEX);
        return combo;
    }

    private int getModeFromCombo(JComboBox<String> combo) {
        return combo.getSelectedIndex() == 1 ? FortressFinderBridge.MODE_CROSS : FortressFinderBridge.MODE_SPAN;
    }

    private int getCrossFilterFromCombo(JComboBox<String> combo) {
        return switch (combo.getSelectedIndex()) {
            case 1 -> FortressFinderBridge.CROSS_FILTER_TRIPLE_QUAD;
            case 2 -> FortressFinderBridge.CROSS_FILTER_QUAD_ONLY;
            default -> FortressFinderBridge.CROSS_FILTER_ALL;
        };
    }

    private int getMcFromCombo(JComboBox<String> combo) {
        int index = combo.getSelectedIndex();
        if (index < 0 || index >= MC_VERSION_CODES.length) {
            return MC_VERSION_CODES[DEFAULT_MC_INDEX];
        }
        return MC_VERSION_CODES[index];
    }

    private void clampSpanEdgeField(JTextField field) {
        if (field == null) return;
        try {
            int v = Integer.parseInt(field.getText().trim());
            if (v < SPAN_EDGE_MIN) {
                JOptionPane.showMessageDialog(this, getString("error.spanEdgeOutOfRange"), getString("prompt.error"),
                        JOptionPane.ERROR_MESSAGE);
                field.setText(String.valueOf(SPAN_EDGE_MIN));
            } else if (v > SPAN_EDGE_MAX) {
                JOptionPane.showMessageDialog(this, getString("error.spanEdgeOutOfRange"), getString("prompt.error"),
                        JOptionPane.ERROR_MESSAGE);
                field.setText(String.valueOf(SPAN_EDGE_MAX));
            }
        } catch (NumberFormatException e) {
            field.setText(String.valueOf(DEFAULT_SPAN_EDGE));
        }
    }

    private int parseSpanEdge(JTextField field) {
        clampSpanEdgeField(field);
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            return DEFAULT_SPAN_EDGE;
        }
    }

    private void clampSpanHeightField(JTextField field) {
        if (field == null) return;
        try {
            int v = Integer.parseInt(field.getText().trim());
            if (v < SPAN_HEIGHT_MIN) {
                JOptionPane.showMessageDialog(this, getString("error.spanHeightOutOfRange"), getString("prompt.error"),
                        JOptionPane.ERROR_MESSAGE);
                field.setText(String.valueOf(SPAN_HEIGHT_MIN));
            } else if (v > SPAN_HEIGHT_MAX) {
                JOptionPane.showMessageDialog(this, getString("error.spanHeightOutOfRange"), getString("prompt.error"),
                        JOptionPane.ERROR_MESSAGE);
                field.setText(String.valueOf(SPAN_HEIGHT_MAX));
            }
        } catch (NumberFormatException e) {
            field.setText(String.valueOf(DEFAULT_SPAN_HEIGHT));
        }
    }

    private int parseSpanHeight(JTextField field) {
        clampSpanHeightField(field);
        try {
            return Integer.parseInt(field.getText().trim());
        } catch (NumberFormatException e) {
            return DEFAULT_SPAN_HEIGHT;
        }
    }

    private FortressSearchRunner.FortressSearchParams buildSearchParams(
            long seed, int minX, int maxX, int minZ, int maxZ,
            JComboBox<String> modeCombo, JComboBox<String> crossCombo, JCheckBox skipBiomeCheck,
            JTextField minLongField, JTextField minShortField, JTextField minHeightField,
            JComboBox<String> mcCombo, int threadCount) {
        return new FortressSearchRunner.FortressSearchParams(
                getModeFromCombo(modeCombo),
                seed,
                minX,
                maxX,
                minZ,
                maxZ,
                getMcFromCombo(mcCombo),
                getCrossFilterFromCombo(crossCombo),
                parseSpanEdge(minLongField),
                parseSpanEdge(minShortField),
                parseSpanHeight(minHeightField),
                skipBiomeCheck != null && skipBiomeCheck.isSelected(),
                threadCount);
    }

    private void applyModeDependentControls(JComboBox<String> modeCombo, JComboBox<String> crossCombo,
            JCheckBox skipBiomeCheck,
            JTextField minLongField, JTextField minShortField, JTextField minHeightField,
            boolean parentEnabled) {
        if (modeCombo == null || crossCombo == null || minLongField == null || minShortField == null
                || minHeightField == null) {
            return;
        }
        if (!parentEnabled) {
            crossCombo.setEnabled(false);
            if (skipBiomeCheck != null) skipBiomeCheck.setEnabled(false);
            minLongField.setEnabled(false);
            minShortField.setEnabled(false);
            minHeightField.setEnabled(false);
            return;
        }
        boolean spanMode = getModeFromCombo(modeCombo) == FortressFinderBridge.MODE_SPAN;
        crossCombo.setEnabled(!spanMode);
        if (skipBiomeCheck != null) skipBiomeCheck.setEnabled(!spanMode);
        minLongField.setEnabled(spanMode);
        minShortField.setEnabled(spanMode);
        minHeightField.setEnabled(spanMode);
    }

    private void ensureMinLongAtLeastMinShort(JTextField minLongField, JTextField minShortField) {
        int minLong = parseSpanEdge(minLongField);
        int minShort = parseSpanEdge(minShortField);
        if (minLong < minShort) {
            minLongField.setText(String.valueOf(minShort));
        }
    }

    private void setSearchParamControlsEnabled(boolean enabled) {
        if (searchModeCombo != null) searchModeCombo.setEnabled(enabled);
        if (searchMcVersionCombo != null) searchMcVersionCombo.setEnabled(enabled);
        applyModeDependentControls(searchModeCombo, searchCrossFilterCombo, searchSkipBiomeCheck,
                searchMinLongField, searchMinShortField, searchMinHeightField, enabled);
        setBoundaryButtonsEnabled(searchBoundaryButtons, enabled);
    }

    private void setListParamControlsEnabled(boolean enabled) {
        if (listSearchModeCombo != null) listSearchModeCombo.setEnabled(enabled);
        if (listMcVersionCombo != null) listMcVersionCombo.setEnabled(enabled);
        applyModeDependentControls(listSearchModeCombo, listCrossFilterCombo, listSkipBiomeCheck,
                listMinLongField, listMinShortField, listMinHeightField, enabled);
        setBoundaryButtonsEnabled(listBoundaryButtons, enabled);
    }

    private static final class BoundaryButtonRefs {
        final JButton inner;
        final JButton northwest;
        final JButton northeast;
        final JButton southwest;
        final JButton southeast;

        BoundaryButtonRefs(JButton inner, JButton northwest, JButton northeast, JButton southwest, JButton southeast) {
            this.inner = inner;
            this.northwest = northwest;
            this.northeast = northeast;
            this.southwest = southwest;
            this.southeast = southeast;
        }
    }

    private JPanel createThreeRowSearchButtonPanel(JButton startButton, JButton pauseButton, JButton stopButton,
                                                   JButton resetButton, BoundaryButtonRefs boundaryButtons) {
        JPanel panel = new JPanel(new GridLayout(3, 1, 0, 2));
        panel.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        row1.add(startButton);
        row1.add(pauseButton);
        row1.add(stopButton);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        row2.add(resetButton);
        row2.add(boundaryButtons.inner);

        JPanel row3 = new JPanel(new FlowLayout(FlowLayout.CENTER, 5, 0));
        row3.add(boundaryButtons.northwest);
        row3.add(boundaryButtons.northeast);
        row3.add(boundaryButtons.southwest);
        row3.add(boundaryButtons.southeast);

        panel.add(row1);
        panel.add(row2);
        panel.add(row3);
        return panel;
    }

    private void setSearchCoordinates(JTextField minX, JTextField maxX, JTextField minZ, JTextField maxZ,
                                      int minXVal, int maxXVal, int minZVal, int maxZVal) {
        minX.setText(String.valueOf(minXVal));
        maxX.setText(String.valueOf(maxXVal));
        minZ.setText(String.valueOf(minZVal));
        maxZ.setText(String.valueOf(maxZVal));
    }

    private int[] squareBoundsFromSide(int side) {
        int min = -side / 2;
        int max = min + side - 1;
        return new int[]{min, max};
    }

    private int parseSquareSide(JTextField sideField, int fallback) {
        if (sideField == null) {
            return fallback;
        }
        try {
            int side = Integer.parseInt(sideField.getText().trim());
            if (side < 1) {
                sideField.setText(String.valueOf(fallback));
                return fallback;
            }
            return side;
        } catch (NumberFormatException e) {
            sideField.setText(String.valueOf(fallback));
            return fallback;
        }
    }

    private void applySquareSideToCoords(JTextField sideField, JTextField minX, JTextField maxX,
                                         JTextField minZ, JTextField maxZ, int fallbackSide) {
        int side = parseSquareSide(sideField, fallbackSide);
        int[] bounds = squareBoundsFromSide(side);
        setSearchCoordinates(minX, maxX, minZ, maxZ, bounds[0], bounds[1], bounds[0], bounds[1]);
    }

    private void setCoordFieldsEnabled(JTextField minX, JTextField maxX, JTextField minZ, JTextField maxZ,
                                       boolean enabled) {
        if (minX != null) minX.setEnabled(enabled);
        if (maxX != null) maxX.setEnabled(enabled);
        if (minZ != null) minZ.setEnabled(enabled);
        if (maxZ != null) maxZ.setEnabled(enabled);
    }

    private void applySquareAreaUiState(JCheckBox check, JTextField sideField,
                                        JTextField minX, JTextField maxX, JTextField minZ, JTextField maxZ,
                                        boolean parentEnabled, int fallbackSide) {
        if (check == null) {
            return;
        }
        boolean square = check.isSelected();
        if (sideField != null) {
            sideField.setEnabled(parentEnabled && square);
        }
        setCoordFieldsEnabled(minX, maxX, minZ, maxZ, parentEnabled && !square);
        if (square && parentEnabled) {
            applySquareSideToCoords(sideField, minX, maxX, minZ, maxZ, fallbackSide);
        }
    }

    private void uncheckSquareArea(JCheckBox check, JTextField sideField,
                                   JTextField minX, JTextField maxX, JTextField minZ, JTextField maxZ,
                                   boolean parentEnabled) {
        if (check == null) {
            return;
        }
        check.setSelected(false);
        applySquareAreaUiState(check, sideField, minX, maxX, minZ, maxZ, parentEnabled, 1);
    }

    private void checkSquareAreaDefaults(JCheckBox check, JTextField sideField,
                                         JTextField minX, JTextField maxX, JTextField minZ, JTextField maxZ,
                                         int defaultSide, boolean parentEnabled) {
        if (sideField != null) {
            sideField.setText(String.valueOf(defaultSide));
        }
        if (check != null) {
            check.setSelected(true);
        }
        applySquareAreaUiState(check, sideField, minX, maxX, minZ, maxZ, parentEnabled, defaultSide);
    }

    private BoundaryButtonRefs createBoundaryButtons(JTextField minXField, JTextField maxXField,
                                                     JTextField minZField, JTextField maxZField,
                                                     Runnable onInnerBorderPreset,
                                                     Runnable onCornerBorderPreset) {
        JButton innerButton = new JButton(getString("button.setInnerBoundary"));
        JButton nwButton = new JButton(getString("button.nwBorderSearch"));
        JButton neButton = new JButton(getString("button.neBorderSearch"));
        JButton swButton = new JButton(getString("button.swBorderSearch"));
        JButton seButton = new JButton(getString("button.seBorderSearch"));

        innerButton.addActionListener(e -> {
            // Overworld border is a square; check square side and keep the same inclusive range.
            if (onInnerBorderPreset != null) {
                onInnerBorderPreset.run();
            } else {
                setSearchCoordinates(minXField, maxXField, minZField, maxZField,
                        BOUNDARY_MIN_X, BOUNDARY_MAX_X, BOUNDARY_MIN_Z, BOUNDARY_MAX_Z);
            }
        });
        nwButton.addActionListener(e -> {
            if (onCornerBorderPreset != null) onCornerBorderPreset.run();
            setSearchCoordinates(minXField, maxXField, minZField, maxZField,
                    EX_BOUNDARY_MIN_X, BOUNDARY_MIN_X - 1, EX_BOUNDARY_MIN_Z, BOUNDARY_MIN_Z - 1);
        });
        neButton.addActionListener(e -> {
            if (onCornerBorderPreset != null) onCornerBorderPreset.run();
            setSearchCoordinates(minXField, maxXField, minZField, maxZField,
                    BOUNDARY_MAX_X + 1, EX_BOUNDARY_MAX_X, EX_BOUNDARY_MIN_Z, BOUNDARY_MIN_Z - 1);
        });
        swButton.addActionListener(e -> {
            if (onCornerBorderPreset != null) onCornerBorderPreset.run();
            setSearchCoordinates(minXField, maxXField, minZField, maxZField,
                    EX_BOUNDARY_MIN_X, BOUNDARY_MIN_X - 1, BOUNDARY_MAX_Z + 1, EX_BOUNDARY_MAX_Z);
        });
        seButton.addActionListener(e -> {
            if (onCornerBorderPreset != null) onCornerBorderPreset.run();
            setSearchCoordinates(minXField, maxXField, minZField, maxZField,
                    BOUNDARY_MAX_X + 1, EX_BOUNDARY_MAX_X, BOUNDARY_MAX_Z + 1, EX_BOUNDARY_MAX_Z);
        });

        return new BoundaryButtonRefs(innerButton, nwButton, neButton, swButton, seButton);
    }

    private void setBoundaryButtonsEnabled(BoundaryButtonRefs refs, boolean enabled) {
        if (refs == null) {
            return;
        }
        refs.inner.setEnabled(enabled);
        refs.northwest.setEnabled(enabled);
        refs.northeast.setEnabled(enabled);
        refs.southwest.setEnabled(enabled);
        refs.southeast.setEnabled(enabled);
    }

    private void updateBoundaryButtonTexts(BoundaryButtonRefs refs) {
        if (refs == null) {
            return;
        }
        refs.inner.setText(getString("button.setInnerBoundary"));
        refs.northwest.setText(getString("button.nwBorderSearch"));
        refs.northeast.setText(getString("button.neBorderSearch"));
        refs.southwest.setText(getString("button.swBorderSearch"));
        refs.southeast.setText(getString("button.seBorderSearch"));
    }

    /**
     * Parse sort score: N from NCrossings, or spanX*spanY*spanZ from span line.
     */
    private long parseScoreFromResultLine(String line) {
        if (line == null || !line.startsWith("/tp ")) return -1;
        int crossIdx = line.indexOf("Crossings");
        if (crossIdx > 0) {
            int start = crossIdx - 1;
            while (start > 0 && Character.isDigit(line.charAt(start - 1))) start--;
            try {
                return Long.parseLong(line.substring(start, crossIdx).trim());
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        int star1 = line.indexOf('*');
        if (star1 > 0) {
            try {
                int space = line.lastIndexOf(' ', star1 - 1);
                if (space < 0) return -1;
                int star2 = line.indexOf('*', star1 + 1);
                long a = Long.parseLong(line.substring(space + 1, star1).trim());
                if (star2 < 0) {
                    long b = Long.parseLong(line.substring(star1 + 1).trim());
                    return a * b;
                }
                long b = Long.parseLong(line.substring(star1 + 1, star2).trim());
                long c = Long.parseLong(line.substring(star2 + 1).trim());
                return a * b * c;
            } catch (NumberFormatException e) {
                return -1;
            }
        }
        return -1;
    }

    private double parseDistanceSquaredFromResultLine(String line) {
        if (line == null || !line.startsWith("/tp ")) {
            return Double.MAX_VALUE;
        }
        String[] parts = line.split("\\s+");
        if (parts.length < 4) {
            return Double.MAX_VALUE;
        }
        try {
            int x = Integer.parseInt(parts[1]);
            int z = Integer.parseInt(parts[3]);
            return (double) x * x + (double) z * z;
        } catch (NumberFormatException e) {
            return Double.MAX_VALUE;
        }
    }

    private void sortSearchResults() {
        sortSearchResultsByDistance();
    }

    private void sortSearchResultsByDistance() {
        String text = searchResultArea.getText().trim();
        if (text.isEmpty()) return;
        String[] lines = text.split("\n");
        List<String> withPos = new ArrayList<>();
        List<String> other = new ArrayList<>();
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("/tp ")) {
                withPos.add(line);
            } else {
                other.add(line);
            }
        }
        withPos.sort((a, b) -> Double.compare(
                parseDistanceSquaredFromResultLine(a),
                parseDistanceSquaredFromResultLine(b)));
        StringBuilder sb = new StringBuilder();
        for (String s : withPos) sb.append(s).append("\n");
        for (String s : other) sb.append(s).append("\n");
        searchResultArea.setText(sb.toString());
    }

    // 搜索相关方法
    private void startSearch() {
        if (isSearchRunning && isSearchPaused) {
            if (fortressRunner != null) {
                fortressRunner.resume();
                isSearchPaused = false;
                searchPauseButton.setText(getString("button.pause"));
            }
            return;
        }

        try {
            // 验证种子
            String seedText = searchSeedField.getText().trim();
            if (seedText.isEmpty()) {
                JOptionPane.showMessageDialog(this, getString("error.seedRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查种子是否为整数
            double seedDouble;
            try {
                seedDouble = Double.parseDouble(seedText);
                if (seedDouble != Math.floor(seedDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.seedMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.seedFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查种子是否超过MC正常种子边界（绝对值超过2^63-1）
            long seed;
            try {
                seed = Long.parseLong(seedText);
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.seedOutOfRange"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 验证线程数
            String threadText = searchThreadCountField.getText().trim();
            double threadDouble;
            try {
                threadDouble = Double.parseDouble(threadText);
                if (threadDouble != Math.floor(threadDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.threadCountMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            int threadCount = (int) threadDouble;
            if (threadCount < 1) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查线程数是否超过CPU核数
            int cpuThreads = Runtime.getRuntime().availableProcessors();
            if (threadCount > cpuThreads) {
                int result = JOptionPane.showConfirmDialog(
                        this,
                        getString("error.threadCountExceedsCPU", cpuThreads, cpuThreads),
                        getString("prompt.adjustThreadCount"),
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE
                );
                if (result == JOptionPane.YES_OPTION) {
                    threadCount = cpuThreads;
                    searchThreadCountField.setText(String.valueOf(cpuThreads));
                } else {
                    return;
                }
            }

            clampSpanEdgeField(searchMinLongField);
            clampSpanEdgeField(searchMinShortField);
            clampSpanHeightField(searchMinHeightField);
            if (getModeFromCombo(searchModeCombo) == FortressFinderBridge.MODE_SPAN) {
                ensureMinLongAtLeastMinShort(searchMinLongField, searchMinShortField);
            }

            if (searchSquareAreaCheck != null && searchSquareAreaCheck.isSelected()) {
                try {
                    int side = Integer.parseInt(searchSquareSideField.getText().trim());
                    if (side < 1) {
                        JOptionPane.showMessageDialog(this, getString("error.squareSideInvalid"),
                                getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    applySquareSideToCoords(searchSquareSideField, minXField, maxXField, minZField, maxZField,
                            DEFAULT_SQUARE_SIDE);
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(this, getString("error.squareSideInvalid"),
                            getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }

            // 验证XZ坐标
            String minXText = minXField.getText().trim();
            String maxXText = maxXField.getText().trim();
            String minZText = minZField.getText().trim();
            String maxZText = maxZField.getText().trim();

            // 检查是否为整数
            double minXDouble, maxXDouble, minZDouble, maxZDouble;
            try {
                minXDouble = Double.parseDouble(minXText);
                if (minXDouble != Math.floor(minXDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.minXMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    minXField.setText(String.valueOf(DEFAULT_MIN_X));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.minXFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                minXField.setText(String.valueOf(DEFAULT_MIN_X));
                return;
            }

            try {
                maxXDouble = Double.parseDouble(maxXText);
                if (maxXDouble != Math.floor(maxXDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.maxXMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    maxXField.setText(String.valueOf(DEFAULT_MAX_X));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.maxXFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                maxXField.setText(String.valueOf(DEFAULT_MAX_X));
                return;
            }

            try {
                minZDouble = Double.parseDouble(minZText);
                if (minZDouble != Math.floor(minZDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.minZMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    minZField.setText(String.valueOf(DEFAULT_MIN_Z));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.minZFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                minZField.setText(String.valueOf(DEFAULT_MIN_Z));
                return;
            }

            try {
                maxZDouble = Double.parseDouble(maxZText);
                if (maxZDouble != Math.floor(maxZDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.maxZMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    maxZField.setText(String.valueOf(DEFAULT_MAX_Z));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.maxZFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                maxZField.setText(String.valueOf(DEFAULT_MAX_Z));
                return;
            }

            int minX = (int) minXDouble;
            int maxX = (int) maxXDouble;
            int minZ = (int) minZDouble;
            int maxZ = (int) maxZDouble;

            if (minX >= maxX) {
                JOptionPane.showMessageDialog(this, getString("error.minXGreaterThanMaxX"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (minZ >= maxZ) {
                JOptionPane.showMessageDialog(this, getString("error.minZGreaterThanMaxZ"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            long searchArea = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
            if (searchArea > FortressSearchRunner.MAX_SEARCH_AREA_BLOCKS) {
                JOptionPane.showMessageDialog(this, getString("error.searchAreaTooLarge"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查世界边界：minX < -30000000, maxX > 30000000, minZ < -30000000, maxZ > 30000000
            boolean outOfBounds = minX < REAL_BOUNDARY_MIN_X || maxX > REAL_BOUNDARY_MAX_X || minZ < REAL_BOUNDARY_MIN_Z || maxZ > REAL_BOUNDARY_MAX_Z;

            if (outOfBounds) {
                int result = JOptionPane.showConfirmDialog(
                        this,
                        getString("error.outOfBounds"),
                        getString("prompt.warning"),
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE
                );
                if (result != JOptionPane.YES_OPTION) {
                    return;
                }
            }

            lastSearchSeed = seed;
            lastSearchMinX = minX;
            lastSearchMaxX = maxX;
            lastSearchMinZ = minZ;
            lastSearchMaxZ = maxZ;
            lastSearchMode = getModeFromCombo(searchModeCombo);
            lastSearchMc = getMcFromCombo(searchMcVersionCombo);
            lastSearchCrossFilter = getCrossFilterFromCombo(searchCrossFilterCombo);
            lastSearchSkipBiome = searchSkipBiomeCheck != null && searchSkipBiomeCheck.isSelected();
            lastSearchMinLong = parseSpanEdge(searchMinLongField);
            lastSearchMinShort = parseSpanEdge(searchMinShortField);
            lastSearchMinHeight = parseSpanHeight(searchMinHeightField);
            lastSearchThreadCount = threadCount;

            isSearchRunning = true;
            isSearchPaused = false;
            searchStartButton.setEnabled(false);
            searchPauseButton.setEnabled(true);
            searchPauseButton.setText(getString("button.pause"));
            searchStopButton.setEnabled(true);
            searchResetButton.setEnabled(false);
            searchSeedField.setEnabled(false);
            searchThreadCountField.setEnabled(false);
            setSearchParamControlsEnabled(false);
            applySquareAreaUiState(searchSquareAreaCheck, searchSquareSideField,
                    minXField, maxXField, minZField, maxZField, false, DEFAULT_SQUARE_SIDE);
            if (searchSquareAreaCheck != null) searchSquareAreaCheck.setEnabled(false);
            if (languageComboBox != null) languageComboBox.setEnabled(false);
            final long resultToken = singleSearchResultToken.incrementAndGet();
            searchResultArea.setText("");
            searchProgressBar.setIndeterminate(false);
            searchProgressBar.setValue(0);
            searchProgressBar.setString(getString("progress.format", 0, 0, 0.0));
            searchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
            searchRemainingTimeLabel.setText(getString("remainingTime.calculating"));

            fortressRunner = new FortressSearchRunner();
            FortressSearchRunner.FortressSearchParams params = buildSearchParams(
                    seed, minX, maxX, minZ, maxZ,
                    searchModeCombo, searchCrossFilterCombo, searchSkipBiomeCheck,
                    searchMinLongField, searchMinShortField, searchMinHeightField,
                    searchMcVersionCombo, threadCount);
            fortressRunner.startFortressSearch(params,
                    info -> updateFortressSearchProgress(resultToken, info),
                    line -> addSearchResult(resultToken, line));

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, getString("error.invalidNumber"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void toggleSearchPause() {
        if (fortressRunner == null || !isSearchRunning) return;
        if (isSearchPaused) {
            fortressRunner.resume();
            isSearchPaused = false;
            searchPauseButton.setText(getString("button.pause"));
        } else {
            fortressRunner.pause();
            isSearchPaused = true;
            searchPauseButton.setText(getString("button.resume"));
        }
        // 运行中（含暂停）不允许改线程数；JNI 线程数仅在开始搜索时传入
        searchThreadCountField.setEnabled(false);
    }

    private void stopSearch() {
        if (fortressRunner != null) {
            fortressRunner.stop();
        }
        singleSearchResultToken.incrementAndGet();
        enableSearchControls();
        if (searchProgressBar != null) {
            searchProgressBar.setIndeterminate(false);
        }
        searchStopButton.setEnabled(false);
        searchRemainingTimeLabel.setText(getString("remainingTime.stopped"));
    }

    private void resetSearchToDefaults() {
        checkSquareAreaDefaults(searchSquareAreaCheck, searchSquareSideField,
                minXField, maxXField, minZField, maxZField, DEFAULT_SQUARE_SIDE, true);
    }

    // 创建从种子列表搜索面板
    private JPanel createListSearchPanel() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // 左侧：输入和进度
        JPanel leftPanel = new JPanel(new BorderLayout());

        // 输入区域
        JPanel inputPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;

        // Seed 文件选择
        gbc.gridx = 0;
        gbc.gridy = 0;
        listSearchSeedFileTitleLabel = new JLabel(getString("label.seedFile"));
        listSearchSeedFileTitleLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchSeedFileTitleLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        JPanel seedFilePanel = new JPanel(new BorderLayout());
        listSearchSeedFileButton = new JButton(getString("button.selectFile"));
        listSearchSeedFileButton.addActionListener(e -> selectSeedFile());
        listSearchSeedFileLabel = new JLabel(getString("label.noFileSelected"));
        listSearchSeedFileLabel.setFont(getLoadedFont());
        seedFilePanel.add(listSearchSeedFileButton, BorderLayout.WEST);
        seedFilePanel.add(listSearchSeedFileLabel, BorderLayout.CENTER);
        inputPanel.add(seedFilePanel, gbc);

        // Thread Count 输入
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchThreadCountLabel = new JLabel(getString("label.threadCount"));
        listSearchThreadCountLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchThreadCountLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listSearchThreadCountField = new JTextField(String.valueOf(Runtime.getRuntime().availableProcessors()), 20);
        listSearchThreadCountField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listSearchThreadCountField, getString("label.threadCount").replace(":", ""));
            }
        });
        inputPanel.add(listSearchThreadCountField, gbc);

        int listRow = 2;
        listSearchModeLabel = new JLabel(getString("label.searchMode"));
        listSearchModeLabel.setFont(getLoadedFont());
        addLabelFieldRow(inputPanel, gbc, listRow++, listSearchModeLabel, listSearchModeCombo = createSearchModeCombo());

        listSearchCrossFilterLabel = new JLabel(getString("label.crossFilter"));
        listSearchCrossFilterLabel.setFont(getLoadedFont());
        addLabelFieldRow(inputPanel, gbc, listRow++, listSearchCrossFilterLabel, listCrossFilterCombo = createCrossFilterCombo());

        listSkipBiomeCheck = new JCheckBox(getString("label.skipBiomeFilter"));
        listSkipBiomeCheck.setFont(getLoadedFont());
        listSkipBiomeCheck.setSelected(false);
        gbc.gridx = 0;
        gbc.gridy = listRow++;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        inputPanel.add(listSkipBiomeCheck, gbc);
        gbc.gridwidth = 1;

        listSearchMinLongLabel = new JLabel(getString("label.minLong"));
        listSearchMinLongLabel.setFont(getLoadedFont());
        listMinLongField = new JTextField(String.valueOf(DEFAULT_SPAN_EDGE), 20);
        listMinLongField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                clampSpanEdgeField(listMinLongField);
            }
        });
        addLabelFieldRow(inputPanel, gbc, listRow++, listSearchMinLongLabel, listMinLongField);

        listSearchMinShortLabel = new JLabel(getString("label.minShort"));
        listSearchMinShortLabel.setFont(getLoadedFont());
        listMinShortField = new JTextField(String.valueOf(DEFAULT_SPAN_EDGE), 20);
        listMinShortField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                clampSpanEdgeField(listMinShortField);
            }
        });
        addLabelFieldRow(inputPanel, gbc, listRow++, listSearchMinShortLabel, listMinShortField);

        listSearchMinHeightLabel = new JLabel(getString("label.minHeight"));
        listSearchMinHeightLabel.setFont(getLoadedFont());
        listMinHeightField = new JTextField(String.valueOf(DEFAULT_SPAN_HEIGHT), 20);
        listMinHeightField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                clampSpanHeightField(listMinHeightField);
            }
        });
        addLabelFieldRow(inputPanel, gbc, listRow++, listSearchMinHeightLabel, listMinHeightField);

        listSearchMcVersionLabel = new JLabel(getString("label.mcVersion"));
        listSearchMcVersionLabel.setFont(getLoadedFont());
        addLabelFieldRow(inputPanel, gbc, listRow++, listSearchMcVersionLabel, listMcVersionCombo = createMcVersionCombo());
        listSearchModeCombo.addActionListener(e -> {
            if (listSearchModeCombo.isEnabled()) {
                applyModeDependentControls(listSearchModeCombo, listCrossFilterCombo, listSkipBiomeCheck,
                        listMinLongField, listMinShortField, listMinHeightField, true);
            }
        });
        applyModeDependentControls(listSearchModeCombo, listCrossFilterCombo, listSkipBiomeCheck,
                listMinLongField, listMinShortField, listMinHeightField, true);

        // MinX 输入
        gbc.gridx = 0;
        gbc.gridy = listRow++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMinXLabel = new JLabel(getString("label.minX"));
        listSearchMinXLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMinXLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMinXField = new JTextField(String.valueOf(DEFAULT_LIST_MIN_X), 20);
        listMinXField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listMinXField, getString("label.minX").replace(":", ""));
            }
        });
        inputPanel.add(listMinXField, gbc);

        // MaxX 输入
        gbc.gridx = 0;
        gbc.gridy = listRow++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMaxXLabel = new JLabel(getString("label.maxX"));
        listSearchMaxXLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMaxXLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMaxXField = new JTextField(String.valueOf(DEFAULT_LIST_MAX_X), 20);
        listMaxXField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listMaxXField, getString("label.maxX").replace(":", ""));
            }
        });
        inputPanel.add(listMaxXField, gbc);

        // MinZ 输入
        gbc.gridx = 0;
        gbc.gridy = listRow++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMinZLabel = new JLabel(getString("label.minZ"));
        listSearchMinZLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMinZLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMinZField = new JTextField(String.valueOf(DEFAULT_LIST_MIN_Z), 20);
        listMinZField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listMinZField, getString("label.minZ").replace(":", ""));
            }
        });
        inputPanel.add(listMinZField, gbc);

        // MaxZ 输入
        gbc.gridx = 0;
        gbc.gridy = listRow++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.weightx = 0;
        listSearchMaxZLabel = new JLabel(getString("label.maxZ"));
        listSearchMaxZLabel.setFont(getLoadedFont());
        inputPanel.add(listSearchMaxZLabel, gbc);
        gbc.gridx = 1;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        listMaxZField = new JTextField(String.valueOf(DEFAULT_LIST_MAX_Z), 20);
        listMaxZField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                validateIntegerInput(listMaxZField, getString("label.maxZ").replace(":", ""));
            }
        });
        inputPanel.add(listMaxZField, gbc);

        listSquareAreaCheck = new JCheckBox(getString("label.squareSide"));
        listSquareAreaCheck.setFont(getLoadedFont());
        listSquareAreaCheck.setSelected(true);
        listSquareSideField = new JTextField(String.valueOf(DEFAULT_LIST_SQUARE_SIDE), 20);
        listSquareSideField.addFocusListener(new java.awt.event.FocusAdapter() {
            public void focusLost(java.awt.event.FocusEvent e) {
                if (listSquareAreaCheck.isSelected()) {
                    applySquareSideToCoords(listSquareSideField, listMinXField, listMaxXField,
                            listMinZField, listMaxZField, DEFAULT_LIST_SQUARE_SIDE);
                }
            }
        });
        addLabelFieldRow(inputPanel, gbc, listRow++, listSquareAreaCheck, listSquareSideField);
        listSquareAreaCheck.addActionListener(e ->
                applySquareAreaUiState(listSquareAreaCheck, listSquareSideField,
                        listMinXField, listMaxXField, listMinZField, listMaxZField, true, DEFAULT_LIST_SQUARE_SIDE));
        applySquareAreaUiState(listSquareAreaCheck, listSquareSideField,
                listMinXField, listMaxXField, listMinZField, listMaxZField, true, DEFAULT_LIST_SQUARE_SIDE);

        listSearchStartButton = new JButton(getString("button.startSearch"));
        listSearchPauseButton = new JButton(getString("button.pause"));
        listSearchStopButton = new JButton(getString("button.stop"));
        listSearchResetButton = new JButton(getString("button.resetList"));
        listSearchPauseButton.setEnabled(false);
        listSearchStopButton.setEnabled(false);
        listBoundaryButtons = createBoundaryButtons(listMinXField, listMaxXField, listMinZField, listMaxZField,
                () -> checkSquareAreaDefaults(listSquareAreaCheck, listSquareSideField,
                        listMinXField, listMaxXField, listMinZField, listMaxZField, BOUNDARY_SQUARE_SIDE, true),
                () -> uncheckSquareArea(listSquareAreaCheck, listSquareSideField,
                        listMinXField, listMaxXField, listMinZField, listMaxZField, true));

        // Static credit text
        JPanel creditPanel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        creditPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        listSearchCreditLabel = new JLabel(buildCreditText());
        listSearchCreditLabel.setFont(getLoadedFont());
        creditPanel.add(listSearchCreditLabel);

        JPanel listSearchButtonPanel = createThreeRowSearchButtonPanel(
                listSearchStartButton, listSearchPauseButton, listSearchStopButton, listSearchResetButton, listBoundaryButtons);

        // 进度区域
        JPanel progressPanel = new JPanel(new GridBagLayout());
        GridBagConstraints pgc = new GridBagConstraints();
        pgc.insets = new Insets(5, 5, 5, 5);
        pgc.anchor = GridBagConstraints.WEST;
        pgc.fill = GridBagConstraints.HORIZONTAL;
        pgc.weightx = 1.0;

        pgc.gridx = 0;
        pgc.gridy = 0;
        pgc.gridwidth = 2;
        listSearchProgressBar = new JProgressBar(0, 100);
        listSearchProgressBar.setStringPainted(true);
        listSearchProgressBar.setString(getString("progress.total", 0, 0, 0.0));
        progressPanel.add(listSearchProgressBar, pgc);

        pgc.gridwidth = 1;
        pgc.gridy = 1;
        listSearchElapsedTimeLabel = new JLabel(getString("elapsedTime", formatTime(0)));
        progressPanel.add(listSearchElapsedTimeLabel, pgc);

        pgc.gridy = 2;
        listSearchRemainingTimeLabel = new JLabel(getString("remainingTime.calculating"));
        progressPanel.add(listSearchRemainingTimeLabel, pgc);

        leftPanel.add(inputPanel, BorderLayout.NORTH);
        leftPanel.add(creditPanel, BorderLayout.CENTER);

        JPanel leftBottomPanel = new JPanel(new BorderLayout());
        leftBottomPanel.add(listSearchButtonPanel, BorderLayout.NORTH);
        leftBottomPanel.add(progressPanel, BorderLayout.CENTER);

        JPanel leftContainer = new JPanel(new BorderLayout());
        leftContainer.add(leftPanel, BorderLayout.CENTER);
        leftContainer.add(leftBottomPanel, BorderLayout.SOUTH);

        // 右侧：结果显示
        listSearchRightPanel = new JPanel(new BorderLayout());
        listSearchRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.border")));
        listSearchResultArea = new JTextArea();
        listSearchResultArea.setEditable(false);
        listSearchResultArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(listSearchResultArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        JPanel exportPanel = new JPanel(new FlowLayout());
        listSearchExportButton = new JButton(getString("button.export"));
        listSearchExportButton.addActionListener(e -> exportListSearchResults());
        listSearchExportSeedListButton = new JButton(getString("button.exportSeedList"));
        listSearchExportSeedListButton.addActionListener(e -> exportSeedList());
        listSortByShapeButton = new JButton(getString("button.sortByShape"));
        listSortByShapeButton.addActionListener(e -> sortListByShape());
        listSortByDistanceButton = new JButton(getString("button.sortByDistance"));
        listSortByDistanceButton.addActionListener(e -> sortListByDistance());
        exportPanel.add(listSearchExportButton);
        exportPanel.add(listSearchExportSeedListButton);
        exportPanel.add(listSortByShapeButton);
        exportPanel.add(listSortByDistanceButton);
        listSearchRightPanel.add(scrollPane, BorderLayout.CENTER);
        listSearchRightPanel.add(exportPanel, BorderLayout.SOUTH);

        // 使用 JSplitPane 分割
        JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftContainer, listSearchRightPanel);
        splitPane.setDividerLocation(600);
        splitPane.setResizeWeight(0.5);

        mainPanel.add(splitPane, BorderLayout.CENTER);

        // 添加事件监听
        listSearchStartButton.addActionListener(e -> startListSearch());
        listSearchPauseButton.addActionListener(e -> toggleListSearchPause());
        listSearchStopButton.addActionListener(e -> stopListSearch());
        listSearchResetButton.addActionListener(e -> resetListSearchToDefaults());

        // 添加输入字段监听，检测参数变化
        addListSearchParameterListeners();

        return mainPanel;
    }

    private void updateFortressSearchProgress(long resultToken, FortressSearchRunner.ProgressInfo info) {
        SwingUtilities.invokeLater(() -> {
            if (resultToken != singleSearchResultToken.get()) {
                return;
            }
            if (info.done()) {
                singleSearchResultToken.incrementAndGet();
                if (isSearchRunning) {
                    enableSearchControls();
                    searchProgressBar.setIndeterminate(false);
                    searchProgressBar.setValue(100);
                    searchProgressBar.setString(getString("progress.complete", info.processed(), info.total()));
                    searchRemainingTimeLabel.setText(getString("remainingTime.completed"));
                }
                return;
            }
            if (!isSearchRunning) return;
            searchProgressBar.setIndeterminate(false);
            int progress = (int) Math.min(100, info.percentage());
            searchProgressBar.setValue(progress);
            searchProgressBar.setString(getString("progress.format", info.processed(), info.total(), info.percentage()));
            if (isSearchPaused) {
                searchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(info.elapsedMs())));
                searchRemainingTimeLabel.setText(getString("remainingTime.paused"));
                return;
            }
            searchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(info.elapsedMs())));
            searchRemainingTimeLabel.setText(info.remainingMs() > 0 ? getString("remainingTime", formatTime(info.remainingMs())) : getString("remainingTime.calculating"));
        });
    }

    private void enableSearchControls() {
        isSearchRunning = false;
        isSearchPaused = false;
        searchStartButton.setEnabled(true);
        searchPauseButton.setEnabled(false);
        searchPauseButton.setText(getString("button.pause"));
        searchStopButton.setEnabled(false);
        searchResetButton.setEnabled(true);
        searchSeedField.setEnabled(true);
        searchThreadCountField.setEnabled(true);
        setSearchParamControlsEnabled(true);
        applySquareAreaUiState(searchSquareAreaCheck, searchSquareSideField,
                minXField, maxXField, minZField, maxZField, true, DEFAULT_SQUARE_SIDE);
        if (searchSquareAreaCheck != null) searchSquareAreaCheck.setEnabled(true);
        if (languageComboBox != null) languageComboBox.setEnabled(true);
    }

    private void addSearchResult(long resultToken, String result) {
        SwingUtilities.invokeLater(() -> {
            if (resultToken != singleSearchResultToken.get()) {
                return;
            }
            if (result == null || result.isEmpty()) {
                return;
            }
            searchResultArea.append(result);
            if (!result.endsWith("\n")) {
                searchResultArea.append("\n");
            }
            sortSearchResultsByDistance();
            searchResultArea.setCaretPosition(searchResultArea.getDocument().getLength());
        });
    }

    private void appendListSearchSeedResults(long resultToken, long seed, List<String> results) {
        if (results == null || results.isEmpty()) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (resultToken != listSearchResultToken.get()) {
                return;
            }
            listSearchResultArea.append(seed + "\n");
            for (String result : results) {
                listSearchResultArea.append(result + "\n");
            }
            sortListByDistance();
            listSearchResultArea.setCaretPosition(listSearchResultArea.getDocument().getLength());
        });
    }

    private void updateListSearchSeedProgress(long resultToken, int completedSeeds, long totalSeeds) {
        listSearchCompletedSeedsCount = completedSeeds;
        SwingUtilities.invokeLater(() -> {
            if (resultToken != listSearchResultToken.get()) {
                return;
            }
            listSearchProgressBar.setValue(completedSeeds);
            listSearchProgressBar.setString(getString("progress.seedsDone", completedSeeds, totalSeeds));
        });
    }

    private boolean runListSeedSearch(
            FortressSearchRunner runner,
            FortressSearchRunner.FortressSearchParams seedParams,
            Consumer<String> seedResultCallback,
            long seed) {
        Thread seedThread = new Thread(
                () -> runner.runFortressSearchBlocking(seedParams, null, seedResultCallback, false),
                "fortressfinder-list-seed-" + seed);
        seedThread.setDaemon(true);
        seedThread.start();

        long deadline = System.currentTimeMillis() + LIST_SEED_MAX_MS;
        while (seedThread.isAlive()) {
            if (!isListSearchRunning) {
                runner.stop();
            }
            long waitMs = Math.min(500L, Math.max(1L, deadline - System.currentTimeMillis()));
            try {
                seedThread.join(waitMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                runner.stop();
                return false;
            }
            if (seedThread.isAlive() && System.currentTimeMillis() >= deadline) {
                System.err.println("Seed " + seed + " exceeded time limit, skipping.");
                runner.stop();
                try {
                    seedThread.join(30_000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return !seedThread.isAlive();
            }
        }
        return true;
    }

    private void finishListSearchUi(long resultToken, long totalSeeds, long elapsedMs) {
        SwingUtilities.invokeLater(() -> {
            if (resultToken != listSearchResultToken.get()) {
                return;
            }
            isListSearchRunning = false;
            isListSearchPaused = false;
            listSearchStartButton.setEnabled(true);
            listSearchPauseButton.setEnabled(false);
            listSearchPauseButton.setText(getString("button.pause"));
            listSearchStopButton.setEnabled(false);
            listSearchResetButton.setEnabled(true);
            listSearchSeedFileButton.setEnabled(true);
            listSearchThreadCountField.setEnabled(true);
            setListParamControlsEnabled(true);
            applySquareAreaUiState(listSquareAreaCheck, listSquareSideField,
                    listMinXField, listMaxXField, listMinZField, listMaxZField, true, DEFAULT_LIST_SQUARE_SIDE);
            if (listSquareAreaCheck != null) listSquareAreaCheck.setEnabled(true);
            listSearchProgressBar.setValue((int) totalSeeds);
            listSearchProgressBar.setString(getString("progress.seedsDone", totalSeeds, totalSeeds));
            listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(elapsedMs)));
            listSearchRemainingTimeLabel.setText(getString("remainingTime.completed"));
            sortListByDistance();
        });
    }

    private void exportSearchResults() {
        String resultText = searchResultArea.getText();
        if (resultText.trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noResultsToExport"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.exportResults"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));
        fileChooser.setSelectedFile(new File(getString("file.searchOutput")));

        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                // 导出所有结果，包括带有"x"标记的无法生成的结果
                writer.print(resultText);
                JOptionPane.showMessageDialog(this, getString("success.export"), getString("prompt.success"), JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, getString("error.exportFailed", e.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }


    private String formatTime(long milliseconds) {
        long totalSeconds = milliseconds / 1000;
        long days = totalSeconds / 86400;
        long hours = (totalSeconds % 86400) / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        return getString("time.format", days, hours, minutes, seconds);
    }

    /**
     * 设置窗口图标
     * 图标文件应放在 src/main/resources/icon.png 或 icon.ico
     */
    private void setWindowIcon() {
        try {
            // 尝试从资源文件加载图标
            java.net.URL iconURL = getClass().getResource("/icon.png");
            if (iconURL == null) {
                iconURL = getClass().getResource("/icon.ico");
            }
            if (iconURL != null) {
                ImageIcon icon = new ImageIcon(iconURL);
                setIconImage(icon.getImage());
            } else {
                // 如果没有找到图标文件，可以创建一个简单的默认图标
                // 或者使用系统默认图标（不设置）
                System.out.println("提示: 未找到图标文件 (icon.png 或 icon.ico)，使用系统默认图标");
            }
        } catch (Exception e) {
            System.err.println("设置图标时出错: " + e.getMessage());
        }
    }

    /**
     * 设置字体
     * 从资源文件加载 font.ttf 字体
     */
    private void setChineseFont() {
        try {
            // 从资源文件加载 font.ttf
            java.io.InputStream fontStream = getClass().getResourceAsStream("/font.ttf");
            if (fontStream == null) {
                System.err.println("错误: 未找到字体文件 font.ttf，请确保文件位于 src/main/resources/font.ttf");
                return;
            }

            // 创建字体
            Font font = Font.createFont(Font.TRUETYPE_FONT, fontStream);
            fontStream.close();

            // 注册字体到系统
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            ge.registerFont(font);

            // 创建指定大小的字体并保存
            loadedFont = font.deriveFont(Font.PLAIN, 12f);

            // 设置全局字体
            UIManager.put("Label.font", loadedFont);
            UIManager.put("Button.font", loadedFont);
            UIManager.put("TextField.font", loadedFont);
            UIManager.put("TextArea.font", loadedFont);
            UIManager.put("ComboBox.font", loadedFont);
            UIManager.put("TabbedPane.font", loadedFont);
            UIManager.put("ProgressBar.font", loadedFont);
            UIManager.put("ToolTip.font", loadedFont);
            UIManager.put("Menu.font", loadedFont);
            UIManager.put("MenuItem.font", loadedFont);
            UIManager.put("CheckBox.font", loadedFont);
            UIManager.put("RadioButton.font", loadedFont);
            UIManager.put("List.font", loadedFont);
            UIManager.put("Table.font", loadedFont);
            UIManager.put("Tree.font", loadedFont);

            System.out.println("成功加载字体: " + font.getFontName() + " (大小: " + loadedFont.getSize() + ")");
        } catch (FontFormatException e) {
            System.err.println("字体文件格式错误: " + e.getMessage());
        } catch (IOException e) {
            System.err.println("读取字体文件时出错: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("加载字体时出错: " + e.getMessage());
        }
    }

    /**
     * 获取加载的字体，如果未加载则返回默认字体
     */
    private Font getLoadedFont() {
        if (loadedFont != null) {
            return loadedFont;
        }
        return new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    }

    /**
     * 切换语言
     */
    private void changeLanguage() {
        // 如果正在搜索或暂停，不允许切换语言
        if (isSearchRunning || isSearchPaused || isListSearchRunning || isListSearchPaused) {
            // 恢复原来的选择
            if (languageComboBox != null) {
                if (currentLocale.getLanguage().equals("zh")) {
                    languageComboBox.setSelectedIndex(0);
                } else {
                    languageComboBox.setSelectedIndex(1);
                }
            }
            return;
        }

        // 根据下拉框索引设置 Locale（0=中文，1=English）
        Locale newLocale;
        if (languageComboBox != null && languageComboBox.getSelectedIndex() == 0) {
            newLocale = new Locale("zh", "CN");
        } else {
            newLocale = new Locale("en", "US");
        }

        // 如果语言没有变化，不执行切换
        if (newLocale.equals(currentLocale)) {
            return;
        }

        // 重新加载ResourceBundle
        try {
            currentLocale = newLocale;
            messages = ResourceBundle.getBundle("messages", currentLocale);
        } catch (Exception e) {
            System.err.println("加载语言资源失败: " + e.getMessage());
            return;
        }


        // 更新所有UI文本
        updateUITexts();
    }

    /**
     * 更新所有UI文本
     */
    private void updateUITexts() {
        SwingUtilities.invokeLater(() -> {
            // 更新窗口标题
            setTitle(getString("window.title"));

            // 更新标签页标题
            JTabbedPane tabbedPane = (JTabbedPane) getContentPane().getComponent(0);
            if (tabbedPane != null) {
                tabbedPane.setTitleAt(0, getString("tab.singleSeedSearch"));
                tabbedPane.setTitleAt(1, getString("tab.listSearch"));
            }

            // 更新单种子搜索面板的所有文本
            updateSingleSeedSearchTexts();

            // 更新列表搜索面板的所有文本
            updateListSearchTexts();
        });
    }

    /**
     * 更新单种子搜索面板的文本
     */
    private void updateSingleSeedSearchTexts() {
        // 更新所有标签文本
        if (searchSeedLabel != null) {
            searchSeedLabel.setText(getString("label.seed"));
        }
        if (searchThreadCountLabel != null) {
            searchThreadCountLabel.setText(getString("label.threadCount"));
        }
        if (searchModeLabel != null) searchModeLabel.setText(getString("label.searchMode"));
        if (searchCrossFilterLabel != null) searchCrossFilterLabel.setText(getString("label.crossFilter"));
        if (searchSkipBiomeCheck != null) searchSkipBiomeCheck.setText(getString("label.skipBiomeFilter"));
        if (searchMinLongLabel != null) searchMinLongLabel.setText(getString("label.minLong"));
        if (searchMinShortLabel != null) searchMinShortLabel.setText(getString("label.minShort"));
        if (searchMinHeightLabel != null) searchMinHeightLabel.setText(getString("label.minHeight"));
        if (searchMcVersionLabel != null) searchMcVersionLabel.setText(getString("label.mcVersion"));
        refreshComboItems(searchModeCombo, new String[]{getString("mode.span"), getString("mode.cross")});
        refreshComboItems(searchCrossFilterCombo, new String[]{
                getString("filter.double"), getString("filter.triple"), getString("filter.quad")
        });
        refreshComboItems(searchMcVersionCombo, mcVersionLabels());
        applyModeDependentControls(searchModeCombo, searchCrossFilterCombo, searchSkipBiomeCheck,
                searchMinLongField, searchMinShortField, searchMinHeightField,
                searchModeCombo != null && searchModeCombo.isEnabled());
        if (searchMinXLabel != null) {
            searchMinXLabel.setText(getString("label.minX"));
        }
        if (searchMaxXLabel != null) {
            searchMaxXLabel.setText(getString("label.maxX"));
        }
        if (searchMinZLabel != null) {
            searchMinZLabel.setText(getString("label.minZ"));
        }
        if (searchMaxZLabel != null) {
            searchMaxZLabel.setText(getString("label.maxZ"));
        }
        if (searchSquareAreaCheck != null) {
            searchSquareAreaCheck.setText(getString("label.squareSide"));
        }
        if (searchLanguageLabel != null) {
            searchLanguageLabel.setText(getString("label.language"));
        }

        // 更新credit文本
        if (searchCreditLabel != null) {
            searchCreditLabel.setText(buildCreditText());
        }

        // 更新右侧面板边框
        if (searchRightPanel != null) {
            searchRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.border")));
        }

        // 更新按钮文本
        if (searchStartButton != null) {
            searchStartButton.setText(getString("button.startSearch"));
        }
        if (searchPauseButton != null) {
            searchPauseButton.setText(isSearchPaused ? getString("button.resume") : getString("button.pause"));
        }
        if (searchStopButton != null) {
            searchStopButton.setText(getString("button.stop"));
        }
        if (searchResetButton != null) {
            searchResetButton.setText(getString("button.reset"));
        }
        if (searchExportButton != null) {
            searchExportButton.setText(getString("button.export"));
        }
        if (searchSortButton != null) {
            searchSortButton.setText(getString("button.sort"));
        }
        updateBoundaryButtonTexts(searchBoundaryButtons);

        // 更新进度条和标签
        if (searchProgressBar != null && !isSearchRunning) {
            searchProgressBar.setIndeterminate(false);
            searchProgressBar.setString(getString("progress.format", 0, 0, 0.0));
        }
        if (searchElapsedTimeLabel != null && !isSearchRunning) {
            searchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
        }
        if (searchRemainingTimeLabel != null && !isSearchRunning) {
            searchRemainingTimeLabel.setText(getString("remainingTime.calculating"));
        }
    }

    /**
     * 更新列表搜索面板的文本
     */
    private void updateListSearchTexts() {
        // 更新所有标签文本
        if (listSearchSeedFileTitleLabel != null) {
            listSearchSeedFileTitleLabel.setText(getString("label.seedFile"));
        }
        if (listSearchThreadCountLabel != null) {
            listSearchThreadCountLabel.setText(getString("label.threadCount"));
        }
        if (listSearchMinXLabel != null) {
            listSearchMinXLabel.setText(getString("label.minX"));
        }
        if (listSearchMaxXLabel != null) {
            listSearchMaxXLabel.setText(getString("label.maxX"));
        }
        if (listSearchMinZLabel != null) {
            listSearchMinZLabel.setText(getString("label.minZ"));
        }
        if (listSearchMaxZLabel != null) {
            listSearchMaxZLabel.setText(getString("label.maxZ"));
        }
        if (listSquareAreaCheck != null) {
            listSquareAreaCheck.setText(getString("label.squareSide"));
        }
        if (listSearchModeLabel != null) listSearchModeLabel.setText(getString("label.searchMode"));
        if (listSearchCrossFilterLabel != null) listSearchCrossFilterLabel.setText(getString("label.crossFilter"));
        if (listSkipBiomeCheck != null) listSkipBiomeCheck.setText(getString("label.skipBiomeFilter"));
        if (listSearchMinLongLabel != null) listSearchMinLongLabel.setText(getString("label.minLong"));
        if (listSearchMinShortLabel != null) listSearchMinShortLabel.setText(getString("label.minShort"));
        if (listSearchMinHeightLabel != null) listSearchMinHeightLabel.setText(getString("label.minHeight"));
        if (listSearchMcVersionLabel != null) listSearchMcVersionLabel.setText(getString("label.mcVersion"));
        refreshComboItems(listSearchModeCombo, new String[]{getString("mode.span"), getString("mode.cross")});
        refreshComboItems(listCrossFilterCombo, new String[]{
                getString("filter.double"), getString("filter.triple"), getString("filter.quad")
        });
        refreshComboItems(listMcVersionCombo, mcVersionLabels());
        applyModeDependentControls(listSearchModeCombo, listCrossFilterCombo, listSkipBiomeCheck,
                listMinLongField, listMinShortField, listMinHeightField,
                listSearchModeCombo != null && listSearchModeCombo.isEnabled());

        // 更新按钮文本
        if (listSearchStartButton != null) {
            listSearchStartButton.setText(getString("button.startSearch"));
        }
        if (listSearchPauseButton != null) {
            listSearchPauseButton.setText(isListSearchPaused ? getString("button.resume") : getString("button.pause"));
        }
        if (listSearchStopButton != null) {
            listSearchStopButton.setText(getString("button.stop"));
        }
        if (listSearchResetButton != null) {
            listSearchResetButton.setText(getString("button.resetList"));
        }
        if (listSearchExportButton != null) {
            listSearchExportButton.setText(getString("button.export"));
        }
        if (listSearchExportSeedListButton != null) {
            listSearchExportSeedListButton.setText(getString("button.exportSeedList"));
        }
        if (listSortByShapeButton != null) {
            listSortByShapeButton.setText(getString("button.sortByShape"));
        }
        if (listSortByDistanceButton != null) {
            listSortByDistanceButton.setText(getString("button.sortByDistance"));
        }
        if (listSearchSeedFileButton != null) {
            listSearchSeedFileButton.setText(getString("button.selectFile"));
        }
        updateBoundaryButtonTexts(listBoundaryButtons);

        // 更新种子文件标签
        if (listSearchSeedFileLabel != null) {
            if (selectedSeedFile != null && selectedSeedFile.exists()) {
                listSearchSeedFileLabel.setText(selectedSeedFile.getName());
            } else {
                listSearchSeedFileLabel.setText(getString("label.noFileSelected"));
            }
        }

        // 更新进度条和标签
        if (listSearchProgressBar != null && !isListSearchRunning) {
            listSearchProgressBar.setString(getString("progress.total", 0, 0, 0.0));
        }
        if (listSearchElapsedTimeLabel != null && !isListSearchRunning) {
            listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
        }
        if (listSearchRemainingTimeLabel != null && !isListSearchRunning) {
            listSearchRemainingTimeLabel.setText(getString("remainingTime.calculating"));
        }

        // 更新credit文本
        if (listSearchCreditLabel != null) {
            listSearchCreditLabel.setText(buildCreditText());
        }

        // 更新右侧面板边框
        if (listSearchRightPanel != null) {
            listSearchRightPanel.setBorder(BorderFactory.createTitledBorder(getString("result.border")));
        }
    }

    // ========== 从种子列表搜索相关方法 ==========

    // 添加搜索参数监听器，检测参数变化（不包括线程数）
    private void addListSearchParameterListeners() {
        addDocumentChangeListener(listMinLongField.getDocument(), this::checkListSearchParameterChange);
        addDocumentChangeListener(listMinShortField.getDocument(), this::checkListSearchParameterChange);
        addDocumentChangeListener(listMinHeightField.getDocument(), this::checkListSearchParameterChange);
        if (listSearchModeCombo != null) {
            listSearchModeCombo.addActionListener(e -> checkListSearchParameterChange());
        }
        if (listCrossFilterCombo != null) {
            listCrossFilterCombo.addActionListener(e -> checkListSearchParameterChange());
        }
        if (listSkipBiomeCheck != null) {
            listSkipBiomeCheck.addActionListener(e -> checkListSearchParameterChange());
        }
        if (listMcVersionCombo != null) {
            listMcVersionCombo.addActionListener(e -> checkListSearchParameterChange());
        }

        // 坐标变化监听
        listMinXField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
        listMaxXField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
        listMinZField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
        listMaxZField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }

            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                checkListSearchParameterChange();
            }
        });
    }

    // 检查搜索参数是否变化（除了线程数）
    private void checkListSearchParameterChange() {
        if (isListSearchRunning && !isListSearchPaused) {
            return; // 运行中且未暂停，不检查
        }

        if (!isListSearchPaused) {
            return; // 未暂停，不检查
        }

        try {
            if (selectedSeedFile == null) return;
            int minX = Integer.parseInt(listMinXField.getText().trim());
            int maxX = Integer.parseInt(listMaxXField.getText().trim());
            int minZ = Integer.parseInt(listMinZField.getText().trim());
            int maxZ = Integer.parseInt(listMaxZField.getText().trim());
            int mode = getModeFromCombo(listSearchModeCombo);
            int mc = getMcFromCombo(listMcVersionCombo);
            int crossFilter = getCrossFilterFromCombo(listCrossFilterCombo);
            boolean skipBiome = listSkipBiomeCheck != null && listSkipBiomeCheck.isSelected();
            int minLong = parseSpanEdge(listMinLongField);
            int minShort = parseSpanEdge(listMinShortField);
            int minHeight = parseSpanHeight(listMinHeightField);

            if (minX != lastListSearchMinX || maxX != lastListSearchMaxX || minZ != lastListSearchMinZ || maxZ != lastListSearchMaxZ
                    || mode != lastListSearchMode || mc != lastListSearchMc || crossFilter != lastListSearchCrossFilter
                    || skipBiome != lastListSearchSkipBiome
                    || minLong != lastListSearchMinLong || minShort != lastListSearchMinShort
                    || minHeight != lastListSearchMinHeight) {
                if (listFortressRunner != null) listFortressRunner.stop();
                isListSearchRunning = false;
                isListSearchPaused = false;
                listSearchStartButton.setEnabled(true);
                listSearchPauseButton.setEnabled(false);
                listSearchPauseButton.setText(getString("button.pause"));
                listSearchStopButton.setEnabled(false);
                listSearchResetButton.setEnabled(true);
                listSearchSeedFileButton.setEnabled(true);
                listSearchThreadCountField.setEnabled(true);
                setListParamControlsEnabled(true);
                applySquareAreaUiState(listSquareAreaCheck, listSquareSideField,
                        listMinXField, listMaxXField, listMinZField, listMaxZField, true, DEFAULT_LIST_SQUARE_SIDE);
                if (listSquareAreaCheck != null) listSquareAreaCheck.setEnabled(true);
                listSearchResultToken.incrementAndGet();
                listSearchResultArea.setText("");
                listSearchProgressBar.setValue(0);
                listSearchProgressBar.setString(getString("progress.total", 0, 0, 0.0));
                listSearchRemainingTimeLabel.setText(getString("remainingTime.reset"));
            }
        } catch (NumberFormatException e) {
            // ignore
        }
    }

    // 选择种子文件
    private void selectSeedFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.selectSeedFile"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));

        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            selectedSeedFile = fileChooser.getSelectedFile();
            listSearchSeedFileLabel.setText(selectedSeedFile.getName());
        }
    }

    // 读取种子列表
    private List<Long> readSeedList(File file) throws IOException {
        List<Long> seeds = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    continue;
                }
                try {
                    long seed = Long.parseLong(line);
                    seeds.add(seed);
                } catch (NumberFormatException e) {
                    // 跳过无效的种子行
                    System.err.println("跳过无效的种子行: " + line);
                }
            }
        }
        return seeds;
    }

    // 列表搜索（河流多阶段，多种子顺序执行）
    private void startListSearch() {
        if (isListSearchRunning && isListSearchPaused) {
            if (listFortressRunner != null) {
                listFortressRunner.resume();
                isListSearchPaused = false;
                listSearchPauseButton.setText(getString("button.pause"));
            }
            return;
        }

        try {
            // 验证种子文件
            if (selectedSeedFile == null || !selectedSeedFile.exists()) {
                JOptionPane.showMessageDialog(this, getString("error.seedFileRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 读取种子列表
            List<Long> seeds;
            try {
                seeds = readSeedList(selectedSeedFile);
                if (seeds.isEmpty()) {
                    JOptionPane.showMessageDialog(this, getString("error.seedFileEmpty"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
                // 在导入时设置进度条为 0/种子数
                final long totalSeeds = seeds.size();
                SwingUtilities.invokeLater(() -> {
                    listSearchProgressBar.setMaximum((int) totalSeeds);
                    listSearchProgressBar.setValue(0);
                    listSearchProgressBar.setString(getString("progress.seedsDone", 0, totalSeeds));
                });
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, getString("error.seedFileReadFailed", e.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 验证线程数
            String threadText = listSearchThreadCountField.getText().trim();
            double threadDouble;
            try {
                threadDouble = Double.parseDouble(threadText);
                if (threadDouble != Math.floor(threadDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.threadCountMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            int threadCount = (int) threadDouble;
            if (threadCount < 1) {
                JOptionPane.showMessageDialog(this, getString("error.threadCountRequired"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            // 检查线程数是否超过CPU核数
            int cpuThreads = Runtime.getRuntime().availableProcessors();
            if (threadCount > cpuThreads) {
                int result = JOptionPane.showConfirmDialog(
                        this,
                        getString("error.threadCountExceedsCPU", cpuThreads, cpuThreads),
                        getString("prompt.adjustThreadCount"),
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE
                );
                if (result == JOptionPane.YES_OPTION) {
                    threadCount = cpuThreads;
                    listSearchThreadCountField.setText(String.valueOf(cpuThreads));
                } else {
                    return;
                }
            }

            clampSpanEdgeField(listMinLongField);
            clampSpanEdgeField(listMinShortField);
            clampSpanHeightField(listMinHeightField);
            if (getModeFromCombo(listSearchModeCombo) == FortressFinderBridge.MODE_SPAN) {
                ensureMinLongAtLeastMinShort(listMinLongField, listMinShortField);
            }

            if (listSquareAreaCheck != null && listSquareAreaCheck.isSelected()) {
                try {
                    int side = Integer.parseInt(listSquareSideField.getText().trim());
                    if (side < 1) {
                        JOptionPane.showMessageDialog(this, getString("error.squareSideInvalid"),
                                getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                    applySquareSideToCoords(listSquareSideField, listMinXField, listMaxXField,
                            listMinZField, listMaxZField, DEFAULT_LIST_SQUARE_SIDE);
                } catch (NumberFormatException e) {
                    JOptionPane.showMessageDialog(this, getString("error.squareSideInvalid"),
                            getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }

            // 验证XZ坐标
            String minXText = listMinXField.getText().trim();
            String maxXText = listMaxXField.getText().trim();
            String minZText = listMinZField.getText().trim();
            String maxZText = listMaxZField.getText().trim();

            // 检查是否为整数
            double minXDouble, maxXDouble, minZDouble, maxZDouble;
            try {
                minXDouble = Double.parseDouble(minXText);
                if (minXDouble != Math.floor(minXDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.minXMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    listMinXField.setText(String.valueOf(DEFAULT_LIST_MIN_X));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.minXFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                listMinXField.setText(String.valueOf(DEFAULT_LIST_MIN_X));
                return;
            }

            try {
                maxXDouble = Double.parseDouble(maxXText);
                if (maxXDouble != Math.floor(maxXDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.maxXMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    listMaxXField.setText(String.valueOf(DEFAULT_LIST_MAX_X));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.maxXFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                listMaxXField.setText(String.valueOf(DEFAULT_LIST_MAX_X));
                return;
            }

            try {
                minZDouble = Double.parseDouble(minZText);
                if (minZDouble != Math.floor(minZDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.minZMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    listMinZField.setText(String.valueOf(DEFAULT_LIST_MIN_Z));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.minZFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                listMinZField.setText(String.valueOf(DEFAULT_LIST_MIN_Z));
                return;
            }

            try {
                maxZDouble = Double.parseDouble(maxZText);
                if (maxZDouble != Math.floor(maxZDouble)) {
                    JOptionPane.showMessageDialog(this, getString("error.maxZMustBeInteger"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                    listMaxZField.setText(String.valueOf(DEFAULT_LIST_MAX_Z));
                    return;
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(this, getString("error.maxZFormatError"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                listMaxZField.setText(String.valueOf(DEFAULT_LIST_MAX_Z));
                return;
            }

            int minX = (int) minXDouble;
            int maxX = (int) maxXDouble;
            int minZ = (int) minZDouble;
            int maxZ = (int) maxZDouble;

            if (minX >= maxX) {
                JOptionPane.showMessageDialog(this, getString("error.minXGreaterThanMaxX"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            if (minZ >= maxZ) {
                JOptionPane.showMessageDialog(this, getString("error.minZGreaterThanMaxZ"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            long listSearchArea = (long) (maxX - minX + 1) * (maxZ - minZ + 1);
            if (listSearchArea > FortressSearchRunner.MAX_SEARCH_AREA_BLOCKS) {
                JOptionPane.showMessageDialog(this, getString("error.searchAreaTooLarge"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
                return;
            }

            lastListSearchMinX = minX;
            lastListSearchMaxX = maxX;
            lastListSearchMinZ = minZ;
            lastListSearchMaxZ = maxZ;
            lastListSearchMode = getModeFromCombo(listSearchModeCombo);
            lastListSearchMc = getMcFromCombo(listMcVersionCombo);
            lastListSearchCrossFilter = getCrossFilterFromCombo(listCrossFilterCombo);
            lastListSearchSkipBiome = listSkipBiomeCheck != null && listSkipBiomeCheck.isSelected();
            lastListSearchMinLong = parseSpanEdge(listMinLongField);
            lastListSearchMinShort = parseSpanEdge(listMinShortField);
            lastListSearchMinHeight = parseSpanHeight(listMinHeightField);
            lastListSearchThreadCount = threadCount;

            isListSearchRunning = true;
            isListSearchPaused = false;
            listSearchCompletedSeedsCount = 0;
            listSearchStartButton.setEnabled(false);
            listSearchPauseButton.setEnabled(true);
            listSearchPauseButton.setText(getString("button.pause"));
            listSearchStopButton.setEnabled(true);
            listSearchResetButton.setEnabled(false);
            listSearchSeedFileButton.setEnabled(false);
            listSearchThreadCountField.setEnabled(false);
            setListParamControlsEnabled(false);
            applySquareAreaUiState(listSquareAreaCheck, listSquareSideField,
                    listMinXField, listMaxXField, listMinZField, listMaxZField, false, DEFAULT_LIST_SQUARE_SIDE);
            if (listSquareAreaCheck != null) listSquareAreaCheck.setEnabled(false);
            final long listResultToken = listSearchResultToken.incrementAndGet();
            listSearchResultArea.setText("");
            listSearchProgressBar.setMaximum((int) seeds.size());
            listSearchProgressBar.setValue(0);
            listSearchProgressBar.setString(getString("progress.seedsDone", 0, seeds.size()));
            listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(0)));
            listSearchRemainingTimeLabel.setText(getString("remainingTime.calculating"));

            seedResults.clear();

            final FortressSearchRunner.FortressSearchParams listParams = buildSearchParams(
                    0, minX, maxX, minZ, maxZ,
                    listSearchModeCombo, listCrossFilterCombo, listSkipBiomeCheck,
                    listMinLongField, listMinShortField, listMinHeightField,
                    listMcVersionCombo, threadCount);
            // Multi-seed: parallelize across seeds; each seed always uses 1 native thread.
            final int seedParallelism = Math.max(1, threadCount);
            final List<Long> seedList = new ArrayList<>(seeds);
            final long totalSeeds = seedList.size();
            final long startTime = System.currentTimeMillis();
            final long[] pausedTimeRef = {0};
            final long[] pauseStartTimeRef = {0};

            Thread progressMonitorThread = new Thread(() -> {
                while (isListSearchRunning) {
                    try {
                        Thread.sleep(100);
                        if (isListSearchPaused) {
                            if (pauseStartTimeRef[0] == 0) {
                                pauseStartTimeRef[0] = System.currentTimeMillis();
                            }
                        } else if (pauseStartTimeRef[0] > 0) {
                            pausedTimeRef[0] += System.currentTimeMillis() - pauseStartTimeRef[0];
                            pauseStartTimeRef[0] = 0;
                        }
                        long currentPausedTime = pausedTimeRef[0];
                        if (pauseStartTimeRef[0] > 0) {
                            currentPausedTime += System.currentTimeMillis() - pauseStartTimeRef[0];
                        }
                        final long elapsedMs = System.currentTimeMillis() - startTime - currentPausedTime;
                        SwingUtilities.invokeLater(() -> {
                            if (listResultToken != listSearchResultToken.get()) {
                                return;
                            }
                            int currentProgress = listSearchCompletedSeedsCount;
                            if (currentProgress > 0 && currentProgress < totalSeeds) {
                                if (isListSearchPaused) {
                                    listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(elapsedMs)));
                                    listSearchRemainingTimeLabel.setText(getString("remainingTime.paused"));
                                    return;
                                }
                                final long remainingMs = elapsedMs > 0
                                        ? (elapsedMs * (totalSeeds - currentProgress) / currentProgress) : 0;
                                listSearchElapsedTimeLabel.setText(getString("elapsedTime", formatTime(elapsedMs)));
                                if (remainingMs > 0) {
                                    listSearchRemainingTimeLabel.setText(getString("remainingTime", formatTime(remainingMs)));
                                } else {
                                    listSearchRemainingTimeLabel.setText(getString("remainingTime.calculating"));
                                }
                            }
                        });
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            });
            progressMonitorThread.setDaemon(true);
            progressMonitorThread.start();

            new Thread(() -> {
                boolean finishedAllSeeds = false;
                ExecutorService executor = Executors.newFixedThreadPool(seedParallelism);
                try {
                    FortressFinderBridge.resetSearchState();
                    AtomicInteger processedSeeds = new AtomicInteger(0);
                    List<Future<?>> futures = new ArrayList<>(seedList.size());

                    for (long seedValue : seedList) {
                        final long seed = seedValue;
                        futures.add(executor.submit(() -> {
                            if (!isListSearchRunning) {
                                return;
                            }
                            seedResults.put(seed, new ArrayList<>());
                            FortressSearchRunner runner = new FortressSearchRunner();
                            listFortressRunner = runner;
                            Consumer<String> seedResultCallback = result -> {
                                if (result == null || result.isEmpty()) {
                                    return;
                                }
                                List<String> lines = seedResults.computeIfAbsent(seed, ignored -> new ArrayList<>());
                                synchronized (lines) {
                                    for (String line : result.split("\n", -1)) {
                                        if (!line.isEmpty()) {
                                            lines.add(line);
                                        }
                                    }
                                }
                            };
                            // Always 1 native thread per seed; parallelism is across seeds.
                            FortressSearchRunner.FortressSearchParams seedParams =
                                    new FortressSearchRunner.FortressSearchParams(
                                            listParams.mode(), seed, minX, maxX, minZ, maxZ,
                                            listParams.mc(), listParams.crossFilter(),
                                            listParams.minLong(), listParams.minShort(),
                                            listParams.minHeight(), listParams.skipBiomeFilter(), 1);
                            try {
                                boolean seedFinished = runListSeedSearch(
                                        runner, seedParams, seedResultCallback, seed);
                                if (!seedFinished && isListSearchRunning) {
                                    System.err.println("List search aborted during seed " + seed);
                                }
                            } catch (Throwable seedError) {
                                System.err.println("Seed " + seed + " failed: " + seedError.getMessage());
                                seedError.printStackTrace();
                                runner.stop();
                            } finally {
                                int completedSeeds = processedSeeds.incrementAndGet();
                                updateListSearchSeedProgress(listResultToken, completedSeeds, totalSeeds);
                                appendListSearchSeedResults(listResultToken, seed, seedResults.get(seed));
                            }
                        }));
                    }

                    for (Future<?> future : futures) {
                        try {
                            future.get();
                        } catch (Exception ignored) {
                        }
                        if (!isListSearchRunning) {
                            break;
                        }
                    }
                    finishedAllSeeds = isListSearchRunning;
                } catch (Throwable loopError) {
                    System.err.println("List search failed: " + loopError.getMessage());
                    loopError.printStackTrace();
                } finally {
                    executor.shutdownNow();
                    try {
                        executor.awaitTermination(30, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    if (!finishedAllSeeds) {
                        return;
                    }
                    long finalPausedTime = pausedTimeRef[0];
                    if (pauseStartTimeRef[0] > 0) {
                        finalPausedTime += System.currentTimeMillis() - pauseStartTimeRef[0];
                    }
                    final long finalElapsedMs = System.currentTimeMillis() - startTime - finalPausedTime;
                    // Rewrite results in seed-file order for stable output across runs.
                    SwingUtilities.invokeLater(() -> {
                        if (listResultToken != listSearchResultToken.get()) {
                            return;
                        }
                        StringBuilder ordered = new StringBuilder();
                        for (Long seed : seedList) {
                            List<String> lines = seedResults.get(seed);
                            if (lines == null || lines.isEmpty()) {
                                continue;
                            }
                            ordered.append(seed).append("\n");
                            synchronized (lines) {
                                for (String line : lines) {
                                    ordered.append(line).append("\n");
                                }
                            }
                        }
                        listSearchResultArea.setText(ordered.toString());
                    });
                    finishListSearchUi(listResultToken, totalSeeds, finalElapsedMs);
                }
            }).start();

        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, getString("error.invalidNumber"), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
        }
    }

    private void toggleListSearchPause() {
        if (!isListSearchRunning) return;
        if (isListSearchPaused) {
            if (listFortressRunner != null) {
                listFortressRunner.resume();
            } else {
                FortressFinderBridge.resume();
            }
            isListSearchPaused = false;
            listSearchPauseButton.setText(getString("button.pause"));
        } else {
            if (listFortressRunner != null) {
                listFortressRunner.pause();
            } else {
                FortressFinderBridge.pause();
            }
            isListSearchPaused = true;
            listSearchPauseButton.setText(getString("button.resume"));
        }
        listSearchThreadCountField.setEnabled(false);
    }

    private void stopListSearch() {
        if (listFortressRunner != null) {
            listFortressRunner.stop();
        } else {
            FortressFinderBridge.stop();
        }
        listSearchResultToken.incrementAndGet();
        isListSearchRunning = false;
        isListSearchPaused = false;
        listSearchStartButton.setEnabled(true);
        listSearchPauseButton.setEnabled(false);
        listSearchPauseButton.setText(getString("button.pause"));
        listSearchStopButton.setEnabled(false);
        listSearchResetButton.setEnabled(true);
        listSearchSeedFileButton.setEnabled(true);
        listSearchThreadCountField.setEnabled(true);
        setListParamControlsEnabled(true);
        applySquareAreaUiState(listSquareAreaCheck, listSquareSideField,
                listMinXField, listMaxXField, listMinZField, listMaxZField, true, DEFAULT_LIST_SQUARE_SIDE);
        if (listSquareAreaCheck != null) listSquareAreaCheck.setEnabled(true);
    }

    private void resetListSearchToDefaults() {
        checkSquareAreaDefaults(listSquareAreaCheck, listSquareSideField,
                listMinXField, listMaxXField, listMinZField, listMaxZField, DEFAULT_LIST_SQUARE_SIDE, true);
    }

    // 解析结果文本，返回种子与河流结果行（x z area ratio%）的映射
    private Map<Long, List<ListFortressResult>> parseListResults() {
        Map<Long, List<ListFortressResult>> parsedResults = new HashMap<>();
        String text = listSearchResultArea.getText().trim();
        if (text.isEmpty()) return parsedResults;
        String[] lines = text.split("\n");
        Long currentSeed = null;
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) continue;
            try {
                long seed = Long.parseLong(line);
                currentSeed = seed;
                parsedResults.putIfAbsent(seed, new ArrayList<>());
            } catch (NumberFormatException e) {
                if (currentSeed != null && line.startsWith("/tp ")) {
                    String[] parts = line.split("\\s+");
                    if (parts.length >= 4) {
                        try {
                            int x = Integer.parseInt(parts[1]);
                            int z = Integer.parseInt(parts[3]);
                            long score = parseScoreFromResultLine(line);
                            if (score >= 0) {
                                parsedResults.get(currentSeed).add(new ListFortressResult(x, z, score, line));
                            }
                        } catch (NumberFormatException ex) { /* skip */ }
                    }
                }
            }
        }
        return parsedResults;
    }

    private static class ListFortressResult {
        final int x, z;
        final long score;
        final String originalLine;

        ListFortressResult(int x, int z, long score, String originalLine) {
            this.x = x;
            this.z = z;
            this.score = score;
            this.originalLine = originalLine;
        }

        double distanceSquared() {
            return (double) x * x + (double) z * z;
        }
    }

    private void sortListByShape() {
        Map<Long, List<ListFortressResult>> parsed = parseListResults();
        if (parsed.isEmpty()) return;
        List<Map.Entry<Long, Long>> byMaxScore = new ArrayList<>();
        for (Map.Entry<Long, List<ListFortressResult>> e : parsed.entrySet()) {
            long maxScore = e.getValue().stream().mapToLong(r -> r.score).max().orElse(0);
            byMaxScore.add(new java.util.AbstractMap.SimpleEntry<>(e.getKey(), maxScore));
        }
        byMaxScore.sort((a, b) -> Long.compare(b.getValue(), a.getValue()));
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Long, Long> e : byMaxScore) {
            sb.append(e.getKey()).append("\n");
            for (ListFortressResult r : parsed.get(e.getKey())) sb.append(r.originalLine).append("\n");
        }
        listSearchResultArea.setText(sb.toString());
    }

    private void sortListByDistance() {
        Map<Long, List<ListFortressResult>> parsed = parseListResults();
        if (parsed.isEmpty()) return;
        List<Map.Entry<Long, Double>> byMinDist = new ArrayList<>();
        for (Map.Entry<Long, List<ListFortressResult>> e : parsed.entrySet()) {
            double minD = e.getValue().stream().mapToDouble(ListFortressResult::distanceSquared).min().orElse(0);
            byMinDist.add(new java.util.AbstractMap.SimpleEntry<>(e.getKey(), minD));
        }
        byMinDist.sort((a, b) -> Double.compare(a.getValue(), b.getValue()));
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<Long, Double> e : byMinDist) {
            sb.append(e.getKey()).append("\n");
            List<ListFortressResult> seedLines = new ArrayList<>(parsed.get(e.getKey()));
            seedLines.sort((a, b) -> Double.compare(a.distanceSquared(), b.distanceSquared()));
            for (ListFortressResult r : seedLines) sb.append(r.originalLine).append("\n");
        }
        listSearchResultArea.setText(sb.toString());
    }

    private void exportListSearchResults() {
        if (listSearchResultArea.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noResultsToExport"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.exportResults"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));
        fileChooser.setSelectedFile(new File(getString("file.searchOutput")));

        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                writer.print(listSearchResultArea.getText());
                JOptionPane.showMessageDialog(this, getString("success.export"), getString("prompt.success"), JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, getString("error.exportFailed", e.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    // 导出种子列表（不含/tp坐标）
    private void exportSeedList() {
        if (listSearchResultArea.getText().trim().isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noResultsToExport"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // 解析结果，提取所有种子
        String text = listSearchResultArea.getText().trim();
        String[] lines = text.split("\n");
        List<Long> seeds = new ArrayList<>();

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            // 跳过/tp开头的坐标行
            if (line.startsWith("/tp ")) {
                continue;
            }
            // 尝试解析为种子
            try {
                long seed = Long.parseLong(line);
                if (!seeds.contains(seed)) {
                    seeds.add(seed);
                }
            } catch (NumberFormatException e) {
                // 忽略无效行
            }
        }

        if (seeds.isEmpty()) {
            JOptionPane.showMessageDialog(this, getString("error.noSeedsFound"), getString("prompt.information"), JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle(getString("dialog.exportSeedList"));
        fileChooser.setFileFilter(new FileNameExtensionFilter(getString("dialog.textFiles"), "txt"));
        fileChooser.setSelectedFile(new File(getString("file.seedList")));

        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File file = fileChooser.getSelectedFile();
            try (PrintWriter writer = new PrintWriter(new FileWriter(file))) {
                for (Long seed : seeds) {
                    writer.println(seed);
                }
                JOptionPane.showMessageDialog(this, getString("success.exportSeeds", seeds.size()), getString("prompt.success"), JOptionPane.INFORMATION_MESSAGE);
            } catch (IOException e) {
                JOptionPane.showMessageDialog(this, getString("error.exportFailed", e.getMessage()), getString("prompt.error"), JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                e.printStackTrace();
            }
            new FortressFinderFrame().setVisible(true);
        });
    }
}

