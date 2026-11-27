
package src.ui;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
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
    //
    // All colours come from Theme (60% background / 30% sidebar
    // and table header / 10% accent on important buttons).
    // Change them in Settings, or edit Theme.java.
    // =====================================================

    private static final String PAGE_PRODUCTS = "products";
    private static final String PAGE_SETTINGS = "settings";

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

    // Page switching (Products / Settings)
    private final CardLayout pageLayout = new CardLayout();
    private JPanel pages;
    private Ui.NavItem navProducts;
    private Ui.NavItem navSettings;
    private String currentPage = PAGE_PRODUCTS;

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

        // Apply the saved theme to Swing before any component is created
        Theme.install();

        setTitle("Stock Overflow | Product Management");

        // Never open taller/wider than the screen (the form was getting cut off)
        Rectangle screen = GraphicsEnvironment
                .getLocalGraphicsEnvironment()
                .getMaximumWindowBounds();

        setSize(
                Math.min(1250, screen.width),
                Math.min(800, screen.height)
        );

        setMinimumSize(
                new Dimension(
                        Math.min(1050, screen.width),
                        Math.min(660, screen.height)
                )
        );

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        setContentPane(createMainPanel());

        loadDropdowns();
        loadProducts();

        setVisible(true);
    }

    // =====================================================
    // REBUILD (used when a setting changes)
    // =====================================================

    private void rebuildUi() {

        String page = currentPage;

        // Keep whatever was typed in the product form
        String name = txtName.getText();
        String unit = txtUnit.getText();
        String price = txtPrice.getText();
        String qty = txtQty.getText();

        setContentPane(createMainPanel());

        loadDropdowns();
        loadProducts();

        txtName.setText(name);
        txtUnit.setText(unit);
        txtPrice.setText(price);
        txtQty.setText(qty);

        showPage(page);

        revalidate();
        repaint();
    }

    // =====================================================
    // MAIN PANEL
    // =====================================================

    private JPanel createMainPanel() {

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.bg());

        // Sidebar
        root.add(createSidebar(), BorderLayout.WEST);

        // Pages
        pages = new JPanel(pageLayout);
        pages.setBackground(Theme.bg());

        pages.add(createProductsPage(), PAGE_PRODUCTS);
        pages.add(createSettingsPage(), PAGE_SETTINGS);

        root.add(pages, BorderLayout.CENTER);

        showPage(PAGE_PRODUCTS);

        return root;
    }

    private JPanel createProductsPage() {

        JPanel page = new JPanel(new BorderLayout(0, 18));
        page.setBackground(Theme.bg());
        page.setBorder(new EmptyBorder(22, 25, 22, 25));

        page.add(createHeader(), BorderLayout.NORTH);
        page.add(createWorkspace(), BorderLayout.CENTER);

        return page;
    }

    private void showPage(String page) {

        currentPage = page;

        pageLayout.show(pages, page);

        navProducts.setActive(PAGE_PRODUCTS.equals(page));
        navSettings.setActive(PAGE_SETTINGS.equals(page));
    }

    // =====================================================
    // SIDEBAR  (the 30% colour)
    // =====================================================

    private JPanel createSidebar() {

        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));

        sidebar.setPreferredSize(
                new Dimension(Math.round(220 * Theme.textSize().scale), 0)
        );
        sidebar.setBackground(Theme.secondary());
        sidebar.setBorder(
                new EmptyBorder(30, 18, 25, 18)
        );

        // Application name
        JLabel lblLogo1 = Ui.label("STOCK", Font.BOLD, 26, Theme.onSecondary());
        JLabel lblLogo2 = Ui.label("OVERFLOW", Font.BOLD, 26, Theme.onSecondary());

        JLabel lblSystem = Ui.label(
                "INVENTORY MANAGEMENT", Font.BOLD, 10, Theme.onSecondaryMuted()
        );

        sidebar.add(lblLogo1);
        sidebar.add(lblLogo2);
        sidebar.add(Box.createVerticalStrut(6));
        sidebar.add(lblSystem);

        sidebar.add(Box.createVerticalStrut(45));

        // Menu heading
        sidebar.add(Ui.caption("MAIN MENU", Theme.onSecondaryMuted()));
        sidebar.add(Box.createVerticalStrut(15));

        // Menu items
        navProducts = new Ui.NavItem("Products", Ui.NavIcon.GRID);
        navSettings = new Ui.NavItem("Settings", Ui.NavIcon.GEAR);

        navProducts.setOnClick(() -> showPage(PAGE_PRODUCTS));
        navSettings.setOnClick(() -> showPage(PAGE_SETTINGS));

        sidebar.add(navProducts);
        sidebar.add(Box.createVerticalStrut(6));
        sidebar.add(navSettings);

        sidebar.add(Box.createVerticalStrut(30));

        sidebar.add(Ui.caption("CATALOG MANAGEMENT", Theme.onSecondaryMuted()));
        sidebar.add(Box.createVerticalStrut(12));

        for (String line : new String[]{
                "Manage your products,",
                "categories, brands, and",
                "suppliers in one place."}) {

            sidebar.add(
                    Ui.label(line, Font.PLAIN, 12, Theme.onSecondaryMuted())
            );
        }

        sidebar.add(Box.createVerticalGlue());

        JSeparator separator = new JSeparator();
        separator.setForeground(
                Theme.mix(Theme.secondary(), Theme.onSecondary(), 0.2f)
        );
        separator.setMaximumSize(
                new Dimension(Integer.MAX_VALUE, 1)
        );

        sidebar.add(separator);
        sidebar.add(Box.createVerticalStrut(15));

        sidebar.add(
                Ui.label("Stock Overflow v1.0", Font.PLAIN, 10, Theme.onSecondaryMuted())
        );

        return sidebar;
    }

    // =====================================================
    // HEADER AND DASHBOARD SUMMARY
    // =====================================================

    private JPanel createHeader() {

        JPanel header = new JPanel(new BorderLayout(0, 18));
        header.setOpaque(false);

        // Title section
        JPanel titlePanel = Ui.column();

        titlePanel.add(Ui.label("Product Management", Font.BOLD, 27, Theme.text()));
        titlePanel.add(Box.createVerticalStrut(5));
        titlePanel.add(
                Ui.label(
                        "Manage your inventory and product information.",
                        Font.PLAIN, 13, Theme.muted()
                )
        );

        // Right-side information
        JLabel lblDateToday = new JLabel(
                "  " + LocalDate.now()
        );

        lblDateToday.setFont(Theme.font(Font.BOLD, 12));
        lblDateToday.setForeground(Theme.muted());

        JPanel datePanel = Ui.panel(new FlowLayout(FlowLayout.RIGHT));
        datePanel.add(lblDateToday);

        JPanel heading = Ui.panel(new BorderLayout());
        heading.add(titlePanel, BorderLayout.WEST);
        heading.add(datePanel, BorderLayout.EAST);

        // Dashboard cards
        JPanel cards = Ui.panel(
                new GridLayout(1, 3, 14, 0)
        );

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

        label.setFont(Theme.font(Font.BOLD, 25));
        label.setForeground(Theme.text());

        return label;
    }

    private JPanel createStatCard(
            String title,
            JLabel value,
            String subtitle
    ) {

        Ui.Card card = new Ui.Card(null);
        card.setLayout(
                new BoxLayout(card, BoxLayout.Y_AXIS)
        );

        card.setBorder(new EmptyBorder(16, 20, 16, 20));

        card.add(Ui.caption(title, Theme.muted()));
        card.add(Box.createVerticalStrut(8));
        card.add(value);
        card.add(Box.createVerticalStrut(5));
        card.add(Ui.label(subtitle, Font.PLAIN, 11, Theme.muted()));

        return card;
    }

    // =====================================================
    // WORKSPACE
    // =====================================================

    private JPanel createWorkspace() {

        JPanel workspace = Ui.panel(new BorderLayout(0, 14));

        workspace.add(createTablePanel(), BorderLayout.CENTER);
        workspace.add(createFormPanel(), BorderLayout.SOUTH);

        return workspace;
    }

    // =====================================================
    // TABLE CELL RENDERERS
    //
    // Every column gets the same side padding, and each column has
    // its own alignment. This is what stops the ID number from
    // touching the product name.
    // =====================================================

    private static final int CELL_PAD = 14;

    private class CellRenderer extends DefaultTableCellRenderer {

        private final int alignment;
        private final boolean currency;

        CellRenderer(int alignment, boolean currency) {
            this.alignment = alignment;
            this.currency = currency;
        }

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
                    table, value, isSelected, false, row, column
            );

            setHorizontalAlignment(alignment);
            setBorder(new EmptyBorder(0, CELL_PAD, 0, CELL_PAD));

            if (currency && value instanceof Number) {
                setText(
                        currencyFormat.format(
                                ((Number) value).doubleValue()
                        )
                );
            }

            return this;
        }
    }

    private class HeaderRenderer extends DefaultTableCellRenderer {

        private final int alignment;

        HeaderRenderer(int alignment) {
            this.alignment = alignment;
        }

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
                    table, value, false, false, row, column
            );

            String text = String.valueOf(value);

            // Small arrow showing which column is sorted
            int modelColumn = table.convertColumnIndexToModel(column);

            for (RowSorter.SortKey key : sorter.getSortKeys()) {

                if (key.getColumn() == modelColumn) {

                    if (key.getSortOrder() == SortOrder.ASCENDING) {
                        text += "  ▲";
                    } else if (key.getSortOrder() == SortOrder.DESCENDING) {
                        text += "  ▼";
                    }
                }
            }

            setText(text);
            setOpaque(true);
            setBackground(Theme.secondary());
            setForeground(Theme.onSecondary());
            setFont(Theme.font(Font.BOLD, 11));
            setHorizontalAlignment(alignment);
            setBorder(new EmptyBorder(8, CELL_PAD, 8, CELL_PAD));

            return this;
        }
    }

    // =====================================================
    // PRODUCT TABLE PANEL
    // =====================================================

    private JPanel createTablePanel() {

        Ui.Card panel = new Ui.Card(new BorderLayout(0, 12));

        panel.setBorder(new EmptyBorder(16, 20, 18, 20));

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

                    component.setBackground(
                            row % 2 == 0 ? Theme.card() : Theme.stripe()
                    );
                }

                return component;
            }
        };

        table.setFont(Theme.font(Font.PLAIN, 12));
        table.setRowHeight(Theme.density().rowHeight);
        table.setForeground(Theme.text());
        table.setBackground(Theme.card());
        table.setSelectionBackground(Theme.accentSoft());
        table.setSelectionForeground(Theme.text());
        table.setGridColor(Theme.border());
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
        table.getTableHeader().setBackground(Theme.secondary());
        table.getTableHeader().setForeground(Theme.onSecondary());
        table.getTableHeader().setPreferredSize(
                new Dimension(0, 40)
        );
        table.getTableHeader().setBorder(BorderFactory.createEmptyBorder());

        // Alignment per column: ID centered, price right, quantity centered
        int[] alignments = {
                SwingConstants.CENTER,  // ID
                SwingConstants.LEFT,    // Product Name
                SwingConstants.LEFT,    // Category
                SwingConstants.LEFT,    // Brand
                SwingConstants.LEFT,    // Supplier
                SwingConstants.LEFT,    // Unit
                SwingConstants.RIGHT,   // Price
                SwingConstants.CENTER,  // Quantity
                SwingConstants.LEFT     // Date Added
        };

        for (int i = 0; i < table.getColumnCount(); i++) {

            table.getColumnModel()
                    .getColumn(i)
                    .setHeaderRenderer(new HeaderRenderer(alignments[i]));

            table.getColumnModel()
                    .getColumn(i)
                    .setCellRenderer(
                            new CellRenderer(alignments[i], i == 6)
                    );
        }

        // Column widths (ID is wide enough to breathe)
        table.getColumnModel().getColumn(0).setPreferredWidth(60);
        table.getColumnModel().getColumn(0).setMinWidth(50);
        table.getColumnModel().getColumn(1).setPreferredWidth(170);
        table.getColumnModel().getColumn(2).setPreferredWidth(110);
        table.getColumnModel().getColumn(3).setPreferredWidth(100);
        table.getColumnModel().getColumn(4).setPreferredWidth(110);
        table.getColumnModel().getColumn(5).setPreferredWidth(70);
        table.getColumnModel().getColumn(6).setPreferredWidth(110);
        table.getColumnModel().getColumn(7).setPreferredWidth(85);
        table.getColumnModel().getColumn(8).setPreferredWidth(105);

        // Search section
        JPanel topPanel = Ui.panel(new BorderLayout(10, 8));

        JPanel titlePanel = Ui.panel(new FlowLayout(FlowLayout.LEFT, 0, 0));

        JLabel lblTableTitle = new JLabel("Product Inventory");

        lblTableTitle.setFont(Theme.font(Font.BOLD, 16));
        lblTableTitle.setForeground(Theme.text());

        lblTableCount = new JLabel("0 products");

        lblTableCount.setFont(Theme.font(Font.PLAIN, 11));
        lblTableCount.setForeground(Theme.muted());

        titlePanel.add(lblTableTitle);
        titlePanel.add(Box.createHorizontalStrut(12));
        titlePanel.add(lblTableCount);

        // Search controls
        JPanel searchPanel = Ui.panel(
                new FlowLayout(FlowLayout.RIGHT, 7, 0)
        );

        txtSearch = new JTextField(17);
        Ui.styleField(txtSearch);
        txtSearch.setFont(Theme.font(Font.PLAIN, 12));

        txtSearch.setPreferredSize(new Dimension(200, 36));
        txtSearch.setToolTipText(
                "Search by product, category, brand, supplier, or unit"
        );

        // Search is an important action -> accent colour
        JButton btnSearch = new Ui.RoundedButton(
                "Search", Ui.ButtonKind.PRIMARY
        );

        JButton btnShowAll = new Ui.RoundedButton(
                "Show All", Ui.ButtonKind.SECONDARY
        );

        searchPanel.add(txtSearch);
        searchPanel.add(btnSearch);
        searchPanel.add(btnShowAll);

        JPanel searchAndTitle = Ui.panel(new BorderLayout());
        searchAndTitle.add(titlePanel, BorderLayout.WEST);
        searchAndTitle.add(searchPanel, BorderLayout.EAST);

        topPanel.add(searchAndTitle, BorderLayout.CENTER);

        // Scrollable table
        JScrollPane scrollPane = new JScrollPane(table);
        Ui.styleScroll(scrollPane);
        scrollPane.setBorder(
                new LineBorder(Theme.border(), 1)
        );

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

        Ui.Card formPanel = new Ui.Card(new BorderLayout(0, 12));

        formPanel.setBorder(new EmptyBorder(16, 20, 18, 20));

        // Form heading
        JLabel lblFormTitle = new JLabel("Product Information");

        lblFormTitle.setFont(Theme.font(Font.BOLD, 16));
        lblFormTitle.setForeground(Theme.text());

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

        lblDate.setFont(Theme.font(Font.PLAIN, 13));
        lblDate.setForeground(Theme.muted());
        lblDate.setOpaque(true);
        lblDate.setBackground(Theme.control());

        lblDate.setBorder(
                BorderFactory.createCompoundBorder(
                        new LineBorder(Theme.border(), 1),
                        new EmptyBorder(9, 10, 9, 10)
                )
        );

        // Add buttons beside dropdowns (quiet buttons)
        JButton btnAddCategory = new Ui.RoundedButton("+", Ui.ButtonKind.SECONDARY);
        JButton btnAddBrand = new Ui.RoundedButton("+", Ui.ButtonKind.SECONDARY);
        JButton btnAddSupplier = new Ui.RoundedButton("+", Ui.ButtonKind.SECONDARY);

        for (JButton b : new JButton[]{btnAddCategory, btnAddBrand, btnAddSupplier}) {
            b.setBorder(new EmptyBorder(8, 12, 8, 12));
            b.setPreferredSize(new Dimension(38, 39));
        }

        btnAddCategory.setToolTipText("Add Category");
        btnAddBrand.setToolTipText("Add Brand");
        btnAddSupplier.setToolTipText("Add Supplier");

        // Form grid
        JPanel grid = Ui.panel(
                new GridLayout(2, 4, 14, 12)
        );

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

        // CRUD buttons: Add + Update are the important ones (accent)
        JButton btnAdd = new Ui.RoundedButton(
                "+  Add Product", Ui.ButtonKind.PRIMARY
        );

        JButton btnUpdate = new Ui.RoundedButton(
                "Update", Ui.ButtonKind.PRIMARY
        );

        JButton btnDelete = new Ui.RoundedButton(
                "Delete", Ui.ButtonKind.SECONDARY
        );

        JButton btnClear = new Ui.RoundedButton(
                "Clear Form", Ui.ButtonKind.SECONDARY
        );

        // Button panel
        JPanel buttonPanel = Ui.panel(
                new FlowLayout(FlowLayout.RIGHT, 9, 0)
        );

        buttonPanel.add(btnClear);
        buttonPanel.add(btnDelete);
        buttonPanel.add(btnUpdate);
        buttonPanel.add(btnAdd);

        // Main form header
        JPanel heading = Ui.panel(new BorderLayout());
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

        JPanel fieldPanel = Ui.column();

        JLabel label = Ui.caption(title, Theme.muted());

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

        JPanel fieldPanel = Ui.column();

        JLabel label = Ui.caption(title, Theme.muted());

        JPanel comboPanel = Ui.panel(new BorderLayout(6, 0));

        comboPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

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

        Ui.styleField(field);

        field.setPreferredSize(
                new Dimension(150, 39)
        );

        return field;
    }

    // =====================================================
    // STYLE COMBOBOX
    // =====================================================

    private void styleComboBox(JComboBox<?> combo) {

        Ui.styleCombo(combo);

        combo.setPreferredSize(
                new Dimension(130, 39)
        );
    }

    // =====================================================
    // SETTINGS PAGE
    // =====================================================

    /** Panel that always matches the scroll pane's width. */
    private static class ScrollablePanel extends JPanel implements Scrollable {

        ScrollablePanel(LayoutManager layout) {
            super(layout);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return 96;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }

    private static final int SETTINGS_MAX_WIDTH = 880;

    private JPanel createSettingsPage() {

        JPanel page = new JPanel(new BorderLayout(0, 18));
        page.setBackground(Theme.bg());
        page.setBorder(new EmptyBorder(22, 25, 0, 25));

        // Heading
        JPanel titlePanel = Ui.column();

        titlePanel.add(Ui.label("Settings", Font.BOLD, 27, Theme.text()));
        titlePanel.add(Box.createVerticalStrut(5));
        titlePanel.add(
                Ui.label(
                        "Customize how Stock Overflow looks. Changes apply right away and are remembered.",
                        Font.PLAIN, 13, Theme.muted()
                )
        );

        page.add(titlePanel, BorderLayout.NORTH);

        // Content
        ScrollablePanel content = new ScrollablePanel(null);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(Theme.bg());
        content.setBorder(new EmptyBorder(0, 0, 25, 0));

        // ---------- Appearance ----------
        Ui.Card appearance = settingsCard("Appearance");

        // Theme tiles
        JPanel tiles = Ui.panel(new FlowLayout(FlowLayout.LEFT, 14, 0));

        for (Theme.Mode mode : Theme.Mode.values()) {

            ModeTile tile = new ModeTile(mode, Theme.mode() == mode);

            tile.setOnClick(() -> {
                if (Theme.mode() != mode) {
                    Theme.setMode(mode);
                    SwingUtilities.invokeLater(this::rebuildUi);
                }
            });

            tiles.add(tile);
        }

        appearance.add(
                settingRow(
                        "Theme",
                        "Light or dark. Dark is easier on the eyes at night.",
                        tiles
                )
        );

        appearance.add(settingDivider());

        // Accent swatches
        JPanel swatches = Ui.panel(new FlowLayout(FlowLayout.LEFT, 12, 0));

        for (Theme.Accent accent : Theme.Accent.values()) {

            Swatch swatch = new Swatch(accent, Theme.accentChoice() == accent);

            swatch.setOnClick(() -> {
                if (Theme.accentChoice() != accent) {
                    Theme.setAccent(accent);
                    SwingUtilities.invokeLater(this::rebuildUi);
                }
            });

            swatches.add(swatch);
        }

        appearance.add(
                settingRow(
                        "Accent color",
                        "The 10% color. It is used only for the important buttons.",
                        swatches
                )
        );

        appearance.add(settingDivider());

        appearance.add(
                settingRow(
                        "Color balance",
                        "60% background, 30% sidebar and headers, 10% accent.",
                        new RatioBar()
                )
        );

        // ---------- Display ----------
        Ui.Card display = settingsCard("Display");

        display.add(
                settingRow(
                        "Text size",
                        "Make text smaller or larger everywhere.",
                        segmented(
                                Theme.TextSize.values(),
                                Theme.textSize(),
                                t -> t.label,
                                t -> {
                                    Theme.setTextSize(t);
                                    SwingUtilities.invokeLater(this::rebuildUi);
                                }
                        )
                )
        );

        display.add(settingDivider());

        display.add(
                settingRow(
                        "Table row height",
                        "Fit more products on screen, or give rows more room.",
                        segmented(
                                Theme.Density.values(),
                                Theme.density(),
                                d -> d.label,
                                d -> {
                                    Theme.setDensity(d);
                                    SwingUtilities.invokeLater(this::rebuildUi);
                                }
                        )
                )
        );

        // ---------- Reset ----------
        JButton btnReset = new Ui.RoundedButton(
                "Reset to defaults", Ui.ButtonKind.SECONDARY
        );

        btnReset.addActionListener(e -> {
            Theme.resetToDefaults();
            SwingUtilities.invokeLater(this::rebuildUi);
        });

        JPanel resetRow = Ui.panel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        resetRow.add(btnReset);

        content.add(capWidth(appearance));
        content.add(Box.createVerticalStrut(16));
        content.add(capWidth(display));
        content.add(Box.createVerticalStrut(16));
        content.add(capWidth(resetRow));

        JScrollPane scroll = new JScrollPane(
                content,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER
        );

        Ui.styleScroll(scroll);
        scroll.getViewport().setBackground(Theme.bg());
        scroll.setBackground(Theme.bg());

        page.add(scroll, BorderLayout.CENTER);

        return page;
    }

    private JComponent capWidth(JComponent c) {

        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(
                new Dimension(SETTINGS_MAX_WIDTH, c.getPreferredSize().height)
        );

        return c;
    }

    private Ui.Card settingsCard(String title) {

        Ui.Card card = new Ui.Card(null);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(18, 22, 12, 22));

        card.add(Ui.label(title, Font.BOLD, 16, Theme.text()));
        card.add(Box.createVerticalStrut(10));

        return card;
    }

    private JPanel settingRow(
            String title,
            String description,
            JComponent control
    ) {

        JPanel row = Ui.panel(new BorderLayout(20, 0));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setBorder(new EmptyBorder(12, 0, 12, 0));

        JPanel text = Ui.column();
        text.add(Ui.label(title, Font.BOLD, 13, Theme.text()));
        text.add(Box.createVerticalStrut(3));
        text.add(Ui.label(description, Font.PLAIN, 12, Theme.muted()));

        JPanel textWrap = Ui.panel(new BorderLayout());
        textWrap.add(text, BorderLayout.NORTH);
        textWrap.setPreferredSize(new Dimension(410, 10));

        JPanel controlWrap = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        controlWrap.add(control);

        row.add(textWrap, BorderLayout.WEST);
        row.add(controlWrap, BorderLayout.CENTER);

        // let the row grow to the tallest part
        int height = Math.max(
                text.getPreferredSize().height,
                control.getPreferredSize().height
        ) + 24;

        row.setPreferredSize(new Dimension(100, height));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));

        return row;
    }

    private JComponent settingDivider() {

        JPanel line = new JPanel() {

            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Theme.border());
                g.fillRect(0, 0, getWidth(), 1);
            }
        };

        line.setOpaque(false);
        line.setAlignmentX(Component.LEFT_ALIGNMENT);
        line.setPreferredSize(new Dimension(100, 1));
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));

        return line;
    }

    /** A row of connected choices; the selected one is shown in high contrast. */
    private <T> JComponent segmented(
            T[] options,
            T selected,
            java.util.function.Function<T, String> labelOf,
            Consumer<T> onPick
    ) {

        return new JComponent() {

            private final int segW = 118;
            private final int segH = 36;

            {
                setPreferredSize(new Dimension(segW * options.length, segH));
                setCursor(new Cursor(Cursor.HAND_CURSOR));

                addMouseListener(new MouseAdapter() {

                    @Override
                    public void mouseClicked(MouseEvent e) {

                        int i = Math.min(
                                options.length - 1,
                                Math.max(0, e.getX() / segW)
                        );

                        if (!options[i].equals(selected)) {
                            onPick.accept(options[i]);
                        }
                    }
                });
            }

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(
                        RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON
                );
                g2.setRenderingHint(
                        RenderingHints.KEY_TEXT_ANTIALIASING,
                        RenderingHints.VALUE_TEXT_ANTIALIAS_ON
                );

                g2.setColor(Theme.control());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);

                g2.setFont(Theme.font(Font.BOLD, 12));
                FontMetrics fm = g2.getFontMetrics();

                for (int i = 0; i < options.length; i++) {

                    boolean on = options[i].equals(selected);

                    if (on) {
                        g2.setColor(Theme.text());
                        g2.fillRoundRect(
                                i * segW + 3, 3, segW - 6, segH - 6, 9, 9
                        );
                    }

                    g2.setColor(on ? Theme.card() : Theme.text());

                    String label = labelOf.apply(options[i]);

                    g2.drawString(
                            label,
                            i * segW + (segW - fm.stringWidth(label)) / 2,
                            (segH + fm.getAscent() - fm.getDescent()) / 2
                    );
                }

                g2.dispose();
            }
        };
    }

    /** Clickable preview of the Light / Dark theme. */
    private static class ModeTile extends JComponent {

        private final Theme.Mode mode;
        private final boolean selected;
        private Runnable onClick = () -> {
        };

        ModeTile(Theme.Mode mode, boolean selected) {

            this.mode = mode;
            this.selected = selected;

            setPreferredSize(new Dimension(170, 118));
            setCursor(new Cursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseClicked(MouseEvent e) {
                    onClick.run();
                }
            });
        }

        void setOnClick(Runnable r) {
            onClick = r;
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );
            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            Theme.Palette p = Theme.palette(mode);

            int w = getWidth() - 2;
            int h = 84;

            // preview frame
            g2.setColor(p.bg);
            g2.fillRoundRect(1, 1, w, h, 12, 12);

            // mini sidebar (30%)
            g2.setClip(new java.awt.geom.RoundRectangle2D.Double(1, 1, w, h, 12, 12));
            g2.setColor(p.secondary);
            g2.fillRect(1, 1, 38, h);

            // mini nav pill (accent)
            g2.setColor(Theme.accent());
            g2.fillRoundRect(8, 14, 24, 7, 4, 4);

            g2.setColor(p.onSecondaryMuted);
            g2.fillRoundRect(8, 27, 24, 5, 3, 3);
            g2.fillRoundRect(8, 37, 24, 5, 3, 3);

            // mini cards
            g2.setColor(p.card);
            g2.fillRoundRect(48, 12, 36, 20, 5, 5);
            g2.fillRoundRect(90, 12, 36, 20, 5, 5);
            g2.fillRoundRect(132, 12, 28, 20, 5, 5);
            g2.fillRoundRect(48, 40, 112, 36, 5, 5);

            g2.setColor(p.muted);
            g2.fillRoundRect(54, 18, 18, 4, 2, 2);
            g2.fillRoundRect(96, 18, 18, 4, 2, 2);
            g2.fillRoundRect(54, 48, 60, 4, 2, 2);
            g2.fillRoundRect(54, 58, 80, 4, 2, 2);

            g2.setClip(null);

            // outline
            if (selected) {
                g2.setColor(Theme.accent());
                g2.setStroke(new BasicStroke(3f));
                g2.drawRoundRect(1, 1, w, h, 12, 12);
            } else {
                g2.setColor(Theme.border());
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(1, 1, w, h, 12, 12);
            }

            // label
            g2.setFont(Theme.font(Font.BOLD, 12));
            g2.setColor(Theme.text());
            FontMetrics fm = g2.getFontMetrics();

            String label = mode.label + (selected ? "  ✓" : "");

            g2.drawString(
                    label,
                    (getWidth() - fm.stringWidth(label)) / 2,
                    h + 22
            );

            g2.dispose();
        }
    }

    /** Round colour choice for the accent colour. */
    private static class Swatch extends JComponent {

        private final Theme.Accent accent;
        private final boolean selected;
        private Runnable onClick = () -> {
        };

        Swatch(Theme.Accent accent, boolean selected) {

            this.accent = accent;
            this.selected = selected;

            setPreferredSize(new Dimension(34, 34));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            setToolTipText(accent.label);

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseClicked(MouseEvent e) {
                    onClick.run();
                }
            });
        }

        void setOnClick(Runnable r) {
            onClick = r;
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );

            if (selected) {
                g2.setColor(Theme.text());
                g2.setStroke(new BasicStroke(2f));
                g2.drawOval(1, 1, getWidth() - 3, getHeight() - 3);
            }

            g2.setColor(accent.color);
            g2.fillOval(5, 5, getWidth() - 10, getHeight() - 10);

            if (selected) {
                g2.setColor(Theme.onColor(accent.color));
                g2.setStroke(new BasicStroke(2f,
                        BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                int cx = getWidth() / 2;
                int cy = getHeight() / 2;
                g2.drawLine(cx - 4, cy, cx - 1, cy + 3);
                g2.drawLine(cx - 1, cy + 3, cx + 4, cy - 3);
            }

            g2.dispose();
        }
    }

    /** Bar showing the 60 / 30 / 10 split of the current theme. */
    private static class RatioBar extends JComponent {

        RatioBar() {
            setPreferredSize(new Dimension(360, 36));
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(
                    RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON
            );
            g2.setRenderingHint(
                    RenderingHints.KEY_TEXT_ANTIALIASING,
                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON
            );

            int w = getWidth();
            int h = getHeight();

            g2.setClip(new java.awt.geom.RoundRectangle2D.Double(0, 0, w, h, 10, 10));

            int w60 = Math.round(w * 0.6f);
            int w30 = Math.round(w * 0.3f);

            g2.setColor(Theme.bg());
            g2.fillRect(0, 0, w60, h);
            g2.setColor(Theme.secondary());
            g2.fillRect(w60, 0, w30, h);
            g2.setColor(Theme.accent());
            g2.fillRect(w60 + w30, 0, w - w60 - w30, h);

            g2.setFont(Theme.font(Font.BOLD, 11));
            FontMetrics fm = g2.getFontMetrics();
            int baseline = (h + fm.getAscent() - fm.getDescent()) / 2;

            g2.setColor(Theme.text());
            g2.drawString("60%", 12, baseline);
            g2.setColor(Theme.onSecondary());
            g2.drawString("30%", w60 + 12, baseline);
            g2.setColor(Theme.onAccent());
            g2.drawString("10%", w60 + w30 + 8, baseline);

            g2.setClip(null);
            g2.setColor(Theme.border());
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);

            g2.dispose();
        }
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

    // Input limits (keep in step with your table column sizes)
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_UNIT_LENGTH = 30;
    private static final double MAX_PRICE = 10_000_000d;
    private static final int MAX_QUANTITY = 10_000_000;

    private static boolean containsControlCharacters(String text) {

        for (int i = 0; i < text.length(); i++) {

            if (Character.isISOControl(text.charAt(i))) {
                return true;
            }
        }

        return false;
    }

    private Product buildProductFromForm(
            Product existingProduct
    ) {

        String name = txtName.getText().trim();
        String unit = txtUnit.getText().trim();

        if (name.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Product name must be " + MAX_NAME_LENGTH
                            + " characters or fewer."
            );
        }

        if (unit.length() > MAX_UNIT_LENGTH) {
            throw new IllegalArgumentException(
                    "Unit must be " + MAX_UNIT_LENGTH
                            + " characters or fewer."
            );
        }

        if (containsControlCharacters(name)
                || containsControlCharacters(unit)) {
            throw new IllegalArgumentException(
                    "Product name and unit cannot contain control characters."
            );
        }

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

        if (!Double.isFinite(price) || price < 0
                || price > MAX_PRICE) {
            throw new IllegalArgumentException(
                    "Price must be between 0 and "
                            + (long) MAX_PRICE + "."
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

        if (quantity < 0 || quantity > MAX_QUANTITY) {
            throw new IllegalArgumentException(
                    "Quantity must be between 0 and "
                            + MAX_QUANTITY + "."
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

        } catch (IllegalArgumentException ex) {

            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Product Validation",
                    JOptionPane.WARNING_MESSAGE
            );

        } catch (Exception ex) {

            // Internal details stay in the console, not in the dialog
            ex.printStackTrace();

            JOptionPane.showMessageDialog(
                    this,
                    "An unexpected error occurred. Nothing was saved.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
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

        } catch (IllegalArgumentException ex) {

            JOptionPane.showMessageDialog(
                    this,
                    ex.getMessage(),
                    "Product Validation",
                    JOptionPane.WARNING_MESSAGE
            );

        } catch (Exception ex) {

            // Internal details stay in the console, not in the dialog
            ex.printStackTrace();

            JOptionPane.showMessageDialog(
                    this,
                    "An unexpected error occurred. Nothing was saved.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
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