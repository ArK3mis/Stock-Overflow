
package src.ui;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import src.dao.*;
import src.model.*;

public class ProductFrame extends JFrame {

    // =====================================================
    // COLORS
    // =====================================================

    private final Color NAVY = new Color(24, 39, 69);
    private final Color BLUE = new Color(49, 112, 220);
    private final Color LIGHT_BG = new Color(244, 247, 251);
    private final Color WHITE = Color.WHITE;
    private final Color DARK_TEXT = new Color(39, 50, 70);
    private final Color GRAY_TEXT = new Color(125, 137, 155);
    private final Color BORDER = new Color(225, 231, 239);
    private final Color GREEN = new Color(35, 155, 105);
    private final Color RED = new Color(220, 75, 75);

    // =====================================================
    // GUI COMPONENTS
    // =====================================================

    private JTable table;
    private DefaultTableModel model;
    private TableRowSorter<DefaultTableModel> sorter;

    private JTextField txtName;
    private JTextField txtPrice;
    private JTextField txtQty;
    private JTextField txtSearch;
    private JTextField txtUnit;

    private JComboBox<Category> cmbCategory;
    private JComboBox<Brand> cmbBrand;
    private JComboBox<Supplier> cmbSupplier;

    private JLabel lblDate;

    // Dashboard summary labels
    private JLabel lblProductCount;
    private JLabel lblTotalQuantity;
    private JLabel lblInventoryValue;
    private JLabel lblTableCount;

    // Products corresponding to the table model rows
    private List<Product> tableProducts = new ArrayList<>();

    // =====================================================
    // DAOs
    // =====================================================

    private final ProductDAO productDAO = new ProductDAO();
    private final CategoryDAO categoryDAO = new CategoryDAO();
    private final BrandDAO brandDAO = new BrandDAO();
    private final SupplierDAO supplierDAO = new SupplierDAO();

    // Currency formatter
    private final NumberFormat currencyFormat =
            NumberFormat.getCurrencyInstance(new Locale("en", "PH"));

    // =====================================================
    // CONSTRUCTOR
    // =====================================================

    public ProductFrame() {

        setTitle("E-Commerce System | Product Management");

        setSize(1250, 800);
        setMinimumSize(new Dimension(1050, 680));

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        setContentPane(createMainPanel());

        loadDropdowns();
        loadProducts();

        setVisible(true);
    }

    // =====================================================
    // MAIN PANEL
    // =====================================================

    private JPanel createMainPanel() {

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(LIGHT_BG);

        // Sidebar
        root.add(createSidebar(), BorderLayout.WEST);

        // Main content
        JPanel mainContent = new JPanel(new BorderLayout(0, 18));
        mainContent.setBackground(LIGHT_BG);
        mainContent.setBorder(
                new EmptyBorder(22, 25, 22, 25)
        );

        mainContent.add(createHeader(), BorderLayout.NORTH);
        mainContent.add(createWorkspace(), BorderLayout.CENTER);

        root.add(mainContent, BorderLayout.CENTER);

        return root;
    }

    // =====================================================
    // SIDEBAR
    // =====================================================

    private JPanel createSidebar() {

        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));

        sidebar.setPreferredSize(new Dimension(220, 0));
        sidebar.setBackground(NAVY);
        sidebar.setBorder(
                new EmptyBorder(30, 18, 25, 18)
        );

        // Application name
        JLabel lblLogo = new JLabel("SHOP");
        lblLogo.setFont(new Font("Arial", Font.BOLD, 30));
        lblLogo.setForeground(Color.WHITE);
        lblLogo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblSystem = new JLabel("E-COMMERCE SYSTEM");
        lblSystem.setFont(new Font("Arial", Font.BOLD, 10));
        lblSystem.setForeground(new Color(130, 175, 255));
        lblSystem.setAlignmentX(Component.LEFT_ALIGNMENT);

        sidebar.add(lblLogo);
        sidebar.add(Box.createVerticalStrut(4));
        sidebar.add(lblSystem);

        sidebar.add(Box.createVerticalStrut(45));

        // Menu heading
        JLabel lblMenu = new JLabel("MAIN MENU");
        lblMenu.setFont(new Font("Arial", Font.BOLD, 10));
        lblMenu.setForeground(new Color(145, 160, 185));
        lblMenu.setAlignmentX(Component.LEFT_ALIGNMENT);

        sidebar.add(lblMenu);
        sidebar.add(Box.createVerticalStrut(15));

        // Active menu
        JLabel lblProducts = new JLabel("  ▦   Products");
        lblProducts.setFont(new Font("Arial", Font.BOLD, 14));
        lblProducts.setForeground(Color.WHITE);
        lblProducts.setOpaque(true);
        lblProducts.setBackground(new Color(49, 112, 220));
        lblProducts.setBorder(
                new EmptyBorder(13, 10, 13, 10)
        );
        lblProducts.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblProducts.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 45)
        );

        sidebar.add(lblProducts);

        sidebar.add(Box.createVerticalStrut(30));

        JLabel lblCatalog = new JLabel("CATALOG MANAGEMENT");
        lblCatalog.setFont(new Font("Arial", Font.BOLD, 10));
        lblCatalog.setForeground(new Color(145, 160, 185));
        lblCatalog.setAlignmentX(Component.LEFT_ALIGNMENT);

        sidebar.add(lblCatalog);
        sidebar.add(Box.createVerticalStrut(12));

        JLabel lblDescription = new JLabel(
                "<html>Manage your products,<br>"
                + "categories, brands, and<br>"
                + "suppliers in one place.</html>"
        );

        lblDescription.setFont(
                new Font("Arial", Font.PLAIN, 12)
        );

        lblDescription.setForeground(
                new Color(185, 195, 215)
        );

        lblDescription.setAlignmentX(Component.LEFT_ALIGNMENT);

        sidebar.add(lblDescription);

        sidebar.add(Box.createVerticalGlue());

        JSeparator separator = new JSeparator();
        separator.setForeground(new Color(65, 80, 110));
        separator.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 1)
        );

        sidebar.add(separator);
        sidebar.add(Box.createVerticalStrut(15));

        JLabel lblVersion = new JLabel("Inventory System v1.0");
        lblVersion.setFont(new Font("Arial", Font.PLAIN, 10));
        lblVersion.setForeground(new Color(145, 160, 185));
        lblVersion.setAlignmentX(Component.LEFT_ALIGNMENT);

        sidebar.add(lblVersion);

        return sidebar;
    }

    // =====================================================
    // HEADER AND DASHBOARD SUMMARY
    // =====================================================

    private JPanel createHeader() {

        JPanel header = new JPanel(new BorderLayout(0, 18));
        header.setBackground(LIGHT_BG);

        // Title section
        JPanel titlePanel = new JPanel();
        titlePanel.setLayout(
                new BoxLayout(titlePanel, BoxLayout.Y_AXIS)
        );
        titlePanel.setBackground(LIGHT_BG);

        JLabel lblTitle = new JLabel("Product Management");

        lblTitle.setFont(
                new Font("Arial", Font.BOLD, 27)
        );

        lblTitle.setForeground(DARK_TEXT);

        JLabel lblSubtitle = new JLabel(
                "Manage your inventory and product information."
        );

        lblSubtitle.setFont(
                new Font("Arial", Font.PLAIN, 13)
        );

        lblSubtitle.setForeground(GRAY_TEXT);

        titlePanel.add(lblTitle);
        titlePanel.add(Box.createVerticalStrut(5));
        titlePanel.add(lblSubtitle);

        // Right-side information
        JLabel lblDateToday = new JLabel(
                "  " + LocalDate.now()
        );

        lblDateToday.setFont(
                new Font("Arial", Font.BOLD, 12)
        );

        lblDateToday.setForeground(GRAY_TEXT);

        JPanel datePanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        datePanel.setBackground(LIGHT_BG);
        datePanel.add(lblDateToday);

        JPanel heading = new JPanel(new BorderLayout());
        heading.setBackground(LIGHT_BG);
        heading.add(titlePanel, BorderLayout.WEST);
        heading.add(datePanel, BorderLayout.EAST);

        // Dashboard cards
        JPanel cards = new JPanel(
                new GridLayout(1, 3, 14, 0)
        );

        cards.setBackground(LIGHT_BG);

        lblProductCount = createMetricLabel();
        lblTotalQuantity = createMetricLabel();
        lblInventoryValue = createMetricLabel();

        cards.add(
                createStatCard(
                        "TOTAL PRODUCTS",
                        lblProductCount,
                        "Registered products"
                )
        );

        cards.add(
                createStatCard(
                        "TOTAL QUANTITY",
                        lblTotalQuantity,
                        "Units in inventory"
                )
        );

        cards.add(
                createStatCard(
                        "INVENTORY VALUE",
                        lblInventoryValue,
                        "Based on current price and quantity"
                )
        );

        header.add(heading, BorderLayout.NORTH);
        header.add(cards, BorderLayout.SOUTH);

        return header;
    }

    private JLabel createMetricLabel() {

        JLabel label = new JLabel("0");

        label.setFont(
                new Font("Arial", Font.BOLD, 25)
        );

        label.setForeground(DARK_TEXT);

        return label;
    }

    private JPanel createStatCard(
            String title,
            JLabel value,
            String subtitle
    ) {

        JPanel card = new JPanel();
        card.setLayout(
                new BoxLayout(card, BoxLayout.Y_AXIS)
        );

        card.setBackground(WHITE);

        card.setBorder(
                BorderFactory.createCompoundBorder(
                        new LineBorder(BORDER, 1),
                        new EmptyBorder(15, 18, 15, 18)
                )
        );

        JLabel lblTitle = new JLabel(title);

        lblTitle.setFont(
                new Font("Arial", Font.BOLD, 10)
        );

        lblTitle.setForeground(GRAY_TEXT);

        JLabel lblSubtitle = new JLabel(subtitle);

        lblSubtitle.setFont(
                new Font("Arial", Font.PLAIN, 11)
        );

        lblSubtitle.setForeground(GRAY_TEXT);

        card.add(lblTitle);
        card.add(Box.createVerticalStrut(8));
        card.add(value);
        card.add(Box.createVerticalStrut(5));
        card.add(lblSubtitle);

        return card;
    }

    // =====================================================
    // WORKSPACE
    // =====================================================

    private JPanel createWorkspace() {

        JPanel workspace = new JPanel(new BorderLayout(0, 14));
        workspace.setBackground(LIGHT_BG);

        workspace.add(createTablePanel(), BorderLayout.CENTER);
        workspace.add(createFormPanel(), BorderLayout.SOUTH);

        return workspace;
    }

    // =====================================================
    // PRODUCT TABLE PANEL
    // =====================================================

    private JPanel createTablePanel() {

        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(WHITE);

        panel.setBorder(
                BorderFactory.createCompoundBorder(
                        new LineBorder(BORDER, 1),
                        new EmptyBorder(15, 18, 15, 18)
                )
        );

        // Column definitions
        model = new DefaultTableModel(
                new String[]{
                        "ID",
                        "Product Name",
                        "Category",
                        "Brand",
                        "Supplier",
                        "Unit",
                        "Price",
                        "Quantity",
                        "Date Added"
                },
                0
        ) {

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int column) {

                if (column == 0) return Integer.class;
                if (column == 6) return Double.class;
                if (column == 7) return Integer.class;

                return String.class;
            }
        };

        // Table with alternating row colors
        table = new JTable(model) {

            @Override
            public Component prepareRenderer(
                    javax.swing.table.TableCellRenderer renderer,
                    int row,
                    int column
            ) {

                Component component =
                        super.prepareRenderer(renderer, row, column);

                if (!isRowSelected(row)) {

                    if (row % 2 == 0) {
                        component.setBackground(WHITE);
                    } else {
                        component.setBackground(
                                new Color(247, 249, 252)
                        );
                    }
                }

                return component;
            }
        };

        table.setFont(new Font("Arial", Font.PLAIN, 12));
        table.setRowHeight(34);
        table.setForeground(DARK_TEXT);
        table.setSelectionBackground(
                new Color(220, 234, 255)
        );
        table.setSelectionForeground(DARK_TEXT);
        table.setGridColor(new Color(238, 241, 246));
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );
        table.setFillsViewportHeight(true);

        // Sorting
        sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);

        // Header styling
        table.getTableHeader().setFont(
                new Font("Arial", Font.BOLD, 11)
        );

        table.getTableHeader().setBackground(NAVY);
        table.getTableHeader().setForeground(WHITE);
        table.getTableHeader().setPreferredSize(
                new Dimension(0, 40)
        );

        DefaultTableCellRenderer headerRenderer =
                new DefaultTableCellRenderer();

        headerRenderer.setBackground(NAVY);
        headerRenderer.setForeground(WHITE);
        headerRenderer.setFont(
                new Font("Arial", Font.BOLD, 11)
        );

        headerRenderer.setBorder(
                new EmptyBorder(8, 8, 8, 8)
        );

        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel()
                    .getColumn(i)
                    .setHeaderRenderer(headerRenderer);
        }

        // Column widths
        table.getColumnModel().getColumn(0).setPreferredWidth(40);
        table.getColumnModel().getColumn(1).setPreferredWidth(160);
        table.getColumnModel().getColumn(2).setPreferredWidth(110);
        table.getColumnModel().getColumn(3).setPreferredWidth(100);
        table.getColumnModel().getColumn(4).setPreferredWidth(110);
        table.getColumnModel().getColumn(5).setPreferredWidth(65);
        table.getColumnModel().getColumn(6).setPreferredWidth(100);
        table.getColumnModel().getColumn(7).setPreferredWidth(75);
        table.getColumnModel().getColumn(8).setPreferredWidth(100);

        // Format price
        DefaultTableCellRenderer priceRenderer =
                new DefaultTableCellRenderer() {

                    @Override
                    public Component getTableCellRendererComponent(
                            JTable table,
                            Object value,
                            boolean isSelected,
                            boolean hasFocus,
                            int row,
                            int column
                    ) {

                        super.getTableCellRendererComponent(
                                table,
                                value,
                                isSelected,
                                hasFocus,
                                row,
                                column
                        );

                        setHorizontalAlignment(SwingConstants.RIGHT);

                        if (value instanceof Number) {
                            setText(
                                    currencyFormat.format(
                                            ((Number) value).doubleValue()
                                    )
                            );
                        }

                        return this;
                    }
                };

        table.getColumnModel()
                .getColumn(6)
                .setCellRenderer(priceRenderer);

        // Right-align quantity
        DefaultTableCellRenderer numberRenderer =
                new DefaultTableCellRenderer();

        numberRenderer.setHorizontalAlignment(
                SwingConstants.CENTER
        );

        table.getColumnModel()
                .getColumn(7)
                .setCellRenderer(numberRenderer);

        // Search section
        JPanel topPanel = new JPanel(new BorderLayout(10, 8));
        topPanel.setBackground(WHITE);

        JPanel titlePanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        titlePanel.setBackground(WHITE);

        JLabel lblTableTitle = new JLabel("Product Inventory");

        lblTableTitle.setFont(
                new Font("Arial", Font.BOLD, 16)
        );

        lblTableTitle.setForeground(DARK_TEXT);

        lblTableCount = new JLabel("0 products");

        lblTableCount.setFont(
                new Font("Arial", Font.PLAIN, 11)
        );

        lblTableCount.setForeground(GRAY_TEXT);

        titlePanel.add(lblTableTitle);
        titlePanel.add(Box.createHorizontalStrut(12));
        titlePanel.add(lblTableCount);

        // Search controls
        JPanel searchPanel = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 7, 0)
        );

        searchPanel.setBackground(WHITE);

        txtSearch = new JTextField(17);
        txtSearch.setFont(
                new Font("Arial", Font.PLAIN, 12)
        );

        txtSearch.setPreferredSize(new Dimension(190, 34));
        txtSearch.setToolTipText(
                "Search by product, category, brand, supplier, or unit"
        );

        txtSearch.setBorder(
                BorderFactory.createCompoundBorder(
                        new LineBorder(BORDER, 1),
                        new EmptyBorder(5, 10, 5, 10)
                )
        );

        JButton btnSearch = createButton(
                "Search",
                BLUE,
                WHITE
        );

        JButton btnShowAll = createButton(
                "Show All",
                new Color(235, 239, 246),
                DARK_TEXT
        );

        searchPanel.add(txtSearch);
        searchPanel.add(btnSearch);
        searchPanel.add(btnShowAll);

        JPanel searchAndTitle = new JPanel(new BorderLayout());
        searchAndTitle.setBackground(WHITE);
        searchAndTitle.add(titlePanel, BorderLayout.WEST);
        searchAndTitle.add(searchPanel, BorderLayout.EAST);

        topPanel.add(searchAndTitle, BorderLayout.CENTER);

        // Scrollable table
        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setBorder(
                new LineBorder(BORDER, 1)
        );

        scrollPane.getViewport().setBackground(WHITE);

        panel.add(topPanel, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);

        // Search actions
        btnSearch.addActionListener(e -> searchProducts());

        txtSearch.addActionListener(e -> searchProducts());

        btnShowAll.addActionListener(e -> {

            txtSearch.setText("");
            sorter.setRowFilter(null);
            updateTableCount();
        });

        // Table selection
        table.getSelectionModel().addListSelectionListener(
                e -> {

                    if (!e.getValueIsAdjusting()) {

                        int row = table.getSelectedRow();

                        if (row >= 0) {
                            populateFormFromTable();
                        }
                    }
                }
        );

        return panel;
    }

    // =====================================================
    // PRODUCT FORM PANEL
    // =====================================================

    private JPanel createFormPanel() {

        JPanel formPanel = new JPanel(new BorderLayout(0, 12));
        formPanel.setBackground(WHITE);

        formPanel.setBorder(
                BorderFactory.createCompoundBorder(
                        new LineBorder(BORDER, 1),
                        new EmptyBorder(15, 18, 15, 18)
                )
        );

        // Form heading
        JLabel lblFormTitle = new JLabel("Product Information");

        lblFormTitle.setFont(
                new Font("Arial", Font.BOLD, 16)
        );

        lblFormTitle.setForeground(DARK_TEXT);

        // Create fields
        txtName = createTextField();
        txtUnit = createTextField();
        txtPrice = createTextField();
        txtQty = createTextField();

        cmbCategory = new JComboBox<>();
        cmbBrand = new JComboBox<>();
        cmbSupplier = new JComboBox<>();

        styleComboBox(cmbCategory);
        styleComboBox(cmbBrand);
        styleComboBox(cmbSupplier);

        lblDate = new JLabel(LocalDate.now().toString());

        lblDate.setFont(
                new Font("Arial", Font.PLAIN, 13)
        );

        lblDate.setForeground(DARK_TEXT);
        lblDate.setOpaque(true);
        lblDate.setBackground(
                new Color(246, 248, 251)
        );

        lblDate.setBorder(
                BorderFactory.createCompoundBorder(
                        new LineBorder(BORDER, 1),
                        new EmptyBorder(9, 10, 9, 10)
                )
        );

        // Add buttons beside dropdowns
        JButton btnAddCategory = createButton(
                "+",
                new Color(235, 241, 251),
                BLUE
        );

        JButton btnAddBrand = createButton(
                "+",
                new Color(235, 241, 251),
                BLUE
        );

        JButton btnAddSupplier = createButton(
                "+",
                new Color(235, 241, 251),
                BLUE
        );

        btnAddCategory.setToolTipText("Add Category");
        btnAddBrand.setToolTipText("Add Brand");
        btnAddSupplier.setToolTipText("Add Supplier");

        // Form grid
        JPanel grid = new JPanel(
                new GridLayout(2, 4, 14, 12)
        );

        grid.setBackground(WHITE);

        grid.add(createField("PRODUCT NAME", txtName));

        grid.add(
                createComboField(
                        "CATEGORY",
                        cmbCategory,
                        btnAddCategory
                )
        );

        grid.add(
                createComboField(
                        "BRAND",
                        cmbBrand,
                        btnAddBrand
                )
        );

        grid.add(
                createComboField(
                        "SUPPLIER",
                        cmbSupplier,
                        btnAddSupplier
                )
        );

        grid.add(createField("UNIT", txtUnit));
        grid.add(createField("PRICE (PHP)", txtPrice));
        grid.add(createField("QUANTITY", txtQty));
        grid.add(createField("DATE ADDED", lblDate));

        // CRUD buttons
        JButton btnAdd = createButton(
                "＋  Add Product",
                BLUE,
                WHITE
        );

        JButton btnUpdate = createButton(
                "Update",
                GREEN,
                WHITE
        );

        JButton btnDelete = createButton(
                "Delete",
                RED,
                WHITE
        );

        JButton btnClear = createButton(
                "Clear Form",
                new Color(235, 239, 246),
                DARK_TEXT
        );

        // Button panel
        JPanel buttonPanel = new JPanel(
                new FlowLayout(FlowLayout.RIGHT, 9, 0)
        );

        buttonPanel.setBackground(WHITE);

        buttonPanel.add(btnClear);
        buttonPanel.add(btnDelete);
        buttonPanel.add(btnUpdate);
        buttonPanel.add(btnAdd);

        // Main form header
        JPanel heading = new JPanel(new BorderLayout());
        heading.setBackground(WHITE);
        heading.add(lblFormTitle, BorderLayout.WEST);
        heading.add(buttonPanel, BorderLayout.EAST);

        formPanel.add(heading, BorderLayout.NORTH);
        formPanel.add(grid, BorderLayout.CENTER);

        // =================================================
        // BUTTON EVENTS
        // =================================================

        btnAdd.addActionListener(e -> addProduct());

        btnUpdate.addActionListener(e -> updateProduct());

        btnDelete.addActionListener(e -> deleteProduct());

        btnClear.addActionListener(e -> clearForm());

        btnAddCategory.addActionListener(e -> addNewCategory());

        btnAddBrand.addActionListener(e -> addNewBrand());

        btnAddSupplier.addActionListener(e -> addNewSupplier());

        return formPanel;
    }

    // =====================================================
    // CREATE FORM FIELD
    // =====================================================

    private JPanel createField(
            String title,
            JComponent component
    ) {

        JPanel fieldPanel = new JPanel();
        fieldPanel.setLayout(
                new BoxLayout(fieldPanel, BoxLayout.Y_AXIS)
        );

        fieldPanel.setBackground(WHITE);

        JLabel label = new JLabel(title);

        label.setFont(
                new Font("Arial", Font.BOLD, 10)
        );

        label.setForeground(GRAY_TEXT);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        component.setAlignmentX(Component.LEFT_ALIGNMENT);

        if (component instanceof JTextField) {
            component.setMaximumSize(
                    new Dimension(Integer.MAX_VALUE, 39)
            );
        }

        if (component instanceof JLabel) {
            component.setMaximumSize(
                    new Dimension(Integer.MAX_VALUE, 39)
            );
        }

        fieldPanel.add(label);
        fieldPanel.add(Box.createVerticalStrut(6));
        fieldPanel.add(component);

        return fieldPanel;
    }

    // =====================================================
    // CREATE DROPDOWN FIELD
    // =====================================================

    private JPanel createComboField(
            String title,
            JComboBox<?> combo,
            JButton addButton
    ) {

        JPanel fieldPanel = new JPanel();
        fieldPanel.setLayout(
                new BoxLayout(fieldPanel, BoxLayout.Y_AXIS)
        );

        fieldPanel.setBackground(WHITE);

        JLabel label = new JLabel(title);

        label.setFont(
                new Font("Arial", Font.BOLD, 10)
        );

        label.setForeground(GRAY_TEXT);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel comboPanel = new JPanel(new BorderLayout(5, 0));
        comboPanel.setBackground(WHITE);

        comboPanel.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 39)
        );

        comboPanel.add(combo, BorderLayout.CENTER);
        comboPanel.add(addButton, BorderLayout.EAST);

        fieldPanel.add(label);
        fieldPanel.add(Box.createVerticalStrut(6));
        fieldPanel.add(comboPanel);

        return fieldPanel;
    }

    // =====================================================
    // CREATE TEXT FIELD
    // =====================================================

    private JTextField createTextField() {

        JTextField field = new JTextField();

        field.setFont(
                new Font("Arial", Font.PLAIN, 13)
        );

        field.setForeground(DARK_TEXT);

        field.setPreferredSize(
                new Dimension(150, 39)
        );

        field.setBorder(
                BorderFactory.createCompoundBorder(
                        new LineBorder(BORDER, 1),
                        new EmptyBorder(7, 10, 7, 10)
                )
        );

        return field;
    }

    // =====================================================
    // STYLE COMBOBOX
    // =====================================================

    private void styleComboBox(JComboBox<?> combo) {

        combo.setFont(
                new Font("Arial", Font.PLAIN, 12)
        );

        combo.setBackground(WHITE);
        combo.setForeground(DARK_TEXT);

        combo.setPreferredSize(
                new Dimension(130, 39)
        );
    }

    // =====================================================
    // CREATE BUTTON
    // =====================================================

    private JButton createButton(
            String text,
            Color background,
            Color foreground
    ) {

        JButton button = new JButton(text);

        button.setFont(
                new Font("Arial", Font.BOLD, 11)
        );

        button.setBackground(background);
        button.setForeground(foreground);

        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setOpaque(true);

        button.setCursor(
                new Cursor(Cursor.HAND_CURSOR)
        );

        button.setBorder(
                new EmptyBorder(10, 15, 10, 15)
        );

        Color hoverColor = background.darker();

        button.addMouseListener(
                new MouseAdapter() {

                    @Override
                    public void mouseEntered(MouseEvent e) {
                        button.setBackground(hoverColor);
                    }

                    @Override
                    public void mouseExited(MouseEvent e) {
                        button.setBackground(background);
                    }
                }
        );

        return button;
    }

    // =====================================================
    // LOAD PRODUCTS
    // =====================================================

    private void loadProducts() {

        model.setRowCount(0);
        tableProducts.clear();

        List<Product> products =
                productDAO.getAllProducts();

        if (products == null) {
            products = new ArrayList<>();
        }

        for (Product p : products) {

            Category cat =
                    categoryDAO.getCategoryById(
                            p.getCategoryId()
                    );

            Brand brand =
                    brandDAO.getBrandById(
                            p.getBrandId()
                    );

            Supplier supplier =
                    supplierDAO.getSupplierById(
                            p.getSupplierId()
                    );

            // Keep product object for accurate row selection
            tableProducts.add(p);

            // Add display values to the table
            model.addRow(
                    new Object[]{
                            p.getId(),
                            p.getName(),
                            displayName(cat),
                            displayName(brand),
                            displayName(supplier),
                            p.getUnit(),
                            p.getPrice(),
                            p.getQuantity(),
                            p.getDateAdded()
                    }
            );
        }

        updateDashboard(products);
        updateTableCount();

        sorter.setRowFilter(null);
    }

    // =====================================================
    // CONVERT OBJECT TO DISPLAY NAME
    // =====================================================

    private String displayName(Object object) {

        return object == null ? "—" : object.toString();
    }

    // =====================================================
    // UPDATE DASHBOARD CARDS
    // =====================================================

    private void updateDashboard(List<Product> products) {

        int productCount = products.size();

        int totalQuantity = 0;

        double inventoryValue = 0;

        for (Product p : products) {

            totalQuantity += p.getQuantity();

            inventoryValue +=
                    p.getPrice() * p.getQuantity();
        }

        lblProductCount.setText(
                String.valueOf(productCount)
        );

        lblTotalQuantity.setText(
                String.valueOf(totalQuantity)
        );

        lblInventoryValue.setText(
                currencyFormat.format(inventoryValue)
        );
    }

    // =====================================================
    // UPDATE TABLE COUNT
    // =====================================================

    private void updateTableCount() {

        int visibleRows = table.getRowCount();

        lblTableCount.setText(
                visibleRows + " products"
        );
    }

    // =====================================================
    // SEARCH PRODUCTS
    // =====================================================

    private void searchProducts() {

        String keyword =
                txtSearch.getText().trim();

        if (keyword.isEmpty()) {

            sorter.setRowFilter(null);

        } else {

            sorter.setRowFilter(
                    RowFilter.regexFilter(
                            "(?i)" + Pattern.quote(keyword)
                    )
            );
        }

        updateTableCount();

        if (table.getRowCount() == 0) {

            Toolkit.getDefaultToolkit().beep();
        }
    }

    // =====================================================
    // LOAD DROPDOWNS
    // =====================================================

    private void loadDropdowns() {

        cmbCategory.removeAllItems();

        for (Category c : categoryDAO.getAllCategories()) {
            cmbCategory.addItem(c);
        }

        cmbBrand.removeAllItems();

        for (Brand b : brandDAO.getAllBrands()) {
            cmbBrand.addItem(b);
        }

        cmbSupplier.removeAllItems();

        for (Supplier s : supplierDAO.getAllSuppliers()) {
            cmbSupplier.addItem(s);
        }
    }

    // =====================================================
    // SELECT DROPDOWN VALUES USING DATABASE ID
    // =====================================================

    private void selectCategoryById(int id) {

        for (int i = 0; i < cmbCategory.getItemCount(); i++) {

            Category category = cmbCategory.getItemAt(i);

            if (category.getId() == id) {
                cmbCategory.setSelectedIndex(i);
                return;
            }
        }
    }

    private void selectBrandById(int id) {

        for (int i = 0; i < cmbBrand.getItemCount(); i++) {

            Brand brand = cmbBrand.getItemAt(i);

            if (brand.getId() == id) {
                cmbBrand.setSelectedIndex(i);
                return;
            }
        }
    }

    private void selectSupplierById(int id) {

        for (int i = 0; i < cmbSupplier.getItemCount(); i++) {

            Supplier supplier = cmbSupplier.getItemAt(i);

            if (supplier.getId() == id) {
                cmbSupplier.setSelectedIndex(i);
                return;
            }
        }
    }

    // =====================================================
    // SELECT NEWLY ADDED DROPDOWN ITEM
    // =====================================================

    private <T> void selectItemByName(
            JComboBox<T> combo,
            String name
    ) {

        for (int i = 0; i < combo.getItemCount(); i++) {

            T item = combo.getItemAt(i);

            if (item != null
                    && item.toString().equalsIgnoreCase(name)) {

                combo.setSelectedIndex(i);
                return;
            }
        }
    }

    // =====================================================
    // POPULATE FORM FROM SELECTED TABLE ROW
    // =====================================================

    private void populateFormFromTable() {

        Product p = getSelectedProduct();

        if (p == null) {
            return;
        }

        txtName.setText(p.getName());

        selectCategoryById(p.getCategoryId());
        selectBrandById(p.getBrandId());
        selectSupplierById(p.getSupplierId());

        txtUnit.setText(p.getUnit());

        txtPrice.setText(
                String.valueOf(p.getPrice())
        );

        txtQty.setText(
                String.valueOf(p.getQuantity())
        );

        lblDate.setText(
                String.valueOf(p.getDateAdded())
        );
    }

    // =====================================================
    // GET SELECTED PRODUCT
    // =====================================================

    private Product getSelectedProduct() {

        int selectedRow = table.getSelectedRow();

        if (selectedRow < 0) {
            return null;
        }

        int modelRow =
                table.convertRowIndexToModel(selectedRow);

        if (modelRow < 0 || modelRow >= tableProducts.size()) {
            return null;
        }

        return tableProducts.get(modelRow);
    }

    // =====================================================
    // VALIDATE AND BUILD PRODUCT OBJECT
    // =====================================================

    private Product buildProductFromForm(
            Product existingProduct
    ) {

        String name = txtName.getText().trim();
        String unit = txtUnit.getText().trim();

        if (name.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please enter the product name."
            );
        }

        if (unit.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please enter the unit."
            );
        }

        Category category =
                (Category) cmbCategory.getSelectedItem();

        Brand brand =
                (Brand) cmbBrand.getSelectedItem();

        Supplier supplier =
                (Supplier) cmbSupplier.getSelectedItem();

        if (category == null) {
            throw new IllegalArgumentException(
                    "Please add or select a category."
            );
        }

        if (brand == null) {
            throw new IllegalArgumentException(
                    "Please add or select a brand."
            );
        }

        if (supplier == null) {
            throw new IllegalArgumentException(
                    "Please add or select a supplier."
            );
        }

        double price;

        try {
            price = Double.parseDouble(
                    txtPrice.getText()
                            .trim()
                            .replace(",", "")
            );
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Please enter a valid product price."
            );
        }

        if (!Double.isFinite(price) || price < 0) {
            throw new IllegalArgumentException(
                    "Price must be a valid non-negative number."
            );
        }

        int quantity;

        try {
            quantity = Integer.parseInt(
                    txtQty.getText().trim()
            );
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Please enter a valid whole-number quantity."
            );
        }

        if (quantity < 0) {
            throw new IllegalArgumentException(
                    "Quantity cannot be negative."
            );
        }

        Product p = new Product();

        if (existingProduct != null) {
            p.setId(existingProduct.getId());
        }

        p.setName(name);
        p.setCategoryId(category.getId());
        p.setBrandId(brand.getId());
        p.setSupplierId(supplier.getId());
        p.setUnit(unit);
        p.setPrice(price);
        p.setQuantity(quantity);

        if (existingProduct == null) {

            p.setDateAdded(LocalDate.now());

        } else {

            p.setDateAdded(
                    LocalDate.parse(lblDate.getText())
            );
        }

        return p;
    }

    // =====================================================
    // ADD PRODUCT
    // =====================================================

    private void addProduct() {

        try {

            Product p = buildProductFromForm(null);

            if (productDAO.addProduct(p)) {

                JOptionPane.showMessageDialog(
                        this,
                        "Product successfully added!",
                        "Success",
                        JOptionPane.INFORMATION_MESSAGE
                );

                loadProducts();
                clearForm();

            } else {

                JOptionPane.showMessageDialog(
                        this,
                        "Unable to add the product.",
                        "Operation Failed",
                        JOptionPane.WARNING_MESSAGE
                );
            }

        } catch (Exception ex) {

            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Product Validation",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }

    // =====================================================
    // UPDATE PRODUCT
    // =====================================================

    private void updateProduct() {

        Product selectedProduct = getSelectedProduct();

        if (selectedProduct == null) {

            JOptionPane.showMessageDialog(
                    this,
                    "Please select a product from the table.",
                    "No Product Selected",
                    JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        try {

            Product p =
                    buildProductFromForm(selectedProduct);

            if (productDAO.updateProduct(p)) {

                JOptionPane.showMessageDialog(
                        this,
                        "Product successfully updated!",
                        "Success",
                        JOptionPane.INFORMATION_MESSAGE
                );

                loadProducts();
                clearForm();

            } else {

                JOptionPane.showMessageDialog(
                        this,
                        "Unable to update the product.",
                        "Operation Failed",
                        JOptionPane.WARNING_MESSAGE
                );
            }

        } catch (Exception ex) {

            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Product Validation",
                    JOptionPane.WARNING_MESSAGE
            );
        }
    }

    // =====================================================
    // DELETE PRODUCT
    // =====================================================

    private void deleteProduct() {

        Product selectedProduct = getSelectedProduct();

        if (selectedProduct == null) {

            JOptionPane.showMessageDialog(
                    this,
                    "Please select a product to delete.",
                    "No Product Selected",
                    JOptionPane.WARNING_MESSAGE
            );

            return;
        }

        int choice = JOptionPane.showConfirmDialog(
                this,
                "Are you sure you want to delete this product?\n\n"
                        + selectedProduct.getName(),
                "Confirm Delete",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (choice == JOptionPane.YES_OPTION) {

            if (productDAO.deleteProduct(
                    selectedProduct.getId()
            )) {

                JOptionPane.showMessageDialog(
                        this,
                        "Product successfully deleted!",
                        "Success",
                        JOptionPane.INFORMATION_MESSAGE
                );

                loadProducts();
                clearForm();

            } else {

                JOptionPane.showMessageDialog(
                        this,
                        "Unable to delete the product.",
                        "Operation Failed",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    // =====================================================
    // CLEAR FORM
    // =====================================================

    private void clearForm() {

        table.clearSelection();

        txtName.setText("");
        txtUnit.setText("");
        txtPrice.setText("");
        txtQty.setText("");

        if (cmbCategory.getItemCount() > 0) {
            cmbCategory.setSelectedIndex(0);
        }

        if (cmbBrand.getItemCount() > 0) {
            cmbBrand.setSelectedIndex(0);
        }

        if (cmbSupplier.getItemCount() > 0) {
            cmbSupplier.setSelectedIndex(0);
        }

        lblDate.setText(
                LocalDate.now().toString()
        );

        txtName.requestFocusInWindow();
    }

    // =====================================================
    // ADD NEW CATEGORY
    // =====================================================

    private void addNewCategory() {

        String name = JOptionPane.showInputDialog(
                this,
                "Enter new category name:",
                "Add Category",
                JOptionPane.PLAIN_MESSAGE
        );

        if (name != null && !name.trim().isEmpty()) {

            name = name.trim();

            if (categoryDAO.addCategory(
                    new Category(0, name)
            )) {

                loadDropdowns();

                selectItemByName(cmbCategory, name);

                JOptionPane.showMessageDialog(
                        this,
                        "Category successfully added!",
                        "Success",
                        JOptionPane.INFORMATION_MESSAGE
                );
            }
        }
    }

    // =====================================================
    // ADD NEW BRAND
    // =====================================================

    private void addNewBrand() {

        String name = JOptionPane.showInputDialog(
                this,
                "Enter new brand name:",
                "Add Brand",
                JOptionPane.PLAIN_MESSAGE
        );

        if (name != null && !name.trim().isEmpty()) {

            name = name.trim();

            if (brandDAO.addBrand(
                    new Brand(0, name)
            )) {

                loadDropdowns();

                selectItemByName(cmbBrand, name);

                JOptionPane.showMessageDialog(
                        this,
                        "Brand successfully added!",
                        "Success",
                        JOptionPane.INFORMATION_MESSAGE
                );
            }
        }
    }

    // =====================================================
    // ADD NEW SUPPLIER
    // =====================================================

    private void addNewSupplier() {

        String name = JOptionPane.showInputDialog(
                this,
                "Enter new supplier name:",
                "Add Supplier",
                JOptionPane.PLAIN_MESSAGE
        );

        if (name != null && !name.trim().isEmpty()) {

            name = name.trim();

            if (supplierDAO.addSupplier(
                    new Supplier(0, name)
            )) {

                loadDropdowns();

                selectItemByName(cmbSupplier, name);

                JOptionPane.showMessageDialog(
                        this,
                        "Supplier successfully added!",
                        "Success",
                        JOptionPane.INFORMATION_MESSAGE
                );
            }
        }
    }

}