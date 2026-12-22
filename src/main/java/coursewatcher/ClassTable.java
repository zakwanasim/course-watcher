package coursewatcher;

import java.awt.Color;
import java.awt.Component;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

// a table with a checkbox in the first column and the status in the second
public class ClassTable extends JTable {
    private DefaultTableModel model;

    public ClassTable(String[] columns, int[] widths) {
        model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 0;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                // Boolean makes swing draw a checkbox
                if (column == 0) {
                    return Boolean.class;
                }
                return Object.class;
            }
        };
        setModel(model);
        setRowHeight(32);
        setShowVerticalLines(false);
        setFillsViewportHeight(true);
        getTableHeader().setReorderingAllowed(false);

        for (int i = 0; i < widths.length; i++) {
            getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        getColumnModel().getColumn(0).setMaxWidth(widths[0]);
        getColumnModel().getColumn(1).setCellRenderer(new StatusRenderer());
    }

    public void addRow(Object[] row) {
        model.addRow(row);
    }

    public void clear() {
        // if they're in the middle of clicking a checkbox it would change the wrong row
        if (isEditing()) {
            getCellEditor().cancelCellEditing();
        }
        model.setRowCount(0);
    }

    // colors the status text
    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            Color color;
            if (value == Status.OPEN) {
                setText("Open");
                color = new Color(26, 127, 55);
            } else if (value == Status.WAITLIST) {
                setText("Waitlist");
                color = new Color(138, 90, 0);
            } else {
                setText("Closed");
                color = new Color(180, 35, 24);
            }
            if (!isSelected) {
                setForeground(color);
            }
            return this;
        }
    }
}
