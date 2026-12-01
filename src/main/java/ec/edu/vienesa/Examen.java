package ec.edu.vienesa;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class Examen {
    private static final int TAMANO = 5;

    public static void main(String[] args) {
        String url = variable("DB_URL", "jdbc:postgresql://localhost:5432/vienesa_examen");
        String usuario = variable("DB_USER", "postgres");
        String clave = System.getenv("DB_PASSWORD");
        if (clave == null) {
            var campo = new JPasswordField(22);
            int opcion = JOptionPane.showConfirmDialog(null, new Object[]{
                url, "Contraseña de PostgreSQL para " + usuario, campo
            }, "Conexión a PostgreSQL", JOptionPane.OK_CANCEL_OPTION);
            if (opcion != JOptionPane.OK_OPTION) return;
            char[] caracteres = campo.getPassword();
            clave = new String(caracteres);
            java.util.Arrays.fill(caracteres, '\0');
            campo.setText("");
        }

        EntityManagerFactory emf = null;
        try {
            emf = Persistence.createEntityManagerFactory("vienesaPU", Map.of(
                "jakarta.persistence.jdbc.url", url,
                "jakarta.persistence.jdbc.user", usuario,
                "jakarta.persistence.jdbc.password", clave,
                "hibernate.hbm2ddl.auto", "update",
                "hibernate.show_sql", "false"));
            cargarEjemplos(emf);
        } catch (RuntimeException error) {
            if (emf != null) emf.close();
            error.printStackTrace();
            JOptionPane.showMessageDialog(null,
                "Revisa que PostgreSQL esté activo, que exista la base y que las credenciales sean correctas.\n"
                    + "Consulta la consola de NetBeans para ver el detalle.",
                "Error de PostgreSQL", JOptionPane.ERROR_MESSAGE);
            return;
        }
        var conexion = emf;
        SwingUtilities.invokeLater(() -> mostrar(conexion));
    }

    private static String variable(String nombre, String defecto) {
        String valor = System.getenv(nombre);
        return valor == null || valor.isBlank() ? defecto : valor;
    }

    static void cargarEjemplos(EntityManagerFactory emf) {
        try (var em = emf.createEntityManager()) {
            var tx = em.getTransaction();
            tx.begin();
            try {
                // El bloqueo evita sembrar dos veces si se abren dos ventanas a la vez.
                em.createNativeQuery("LOCK TABLE categoria IN SHARE ROW EXCLUSIVE MODE").executeUpdate();
                long categorias = em.createQuery("SELECT COUNT(c) FROM Categoria c", Long.class)
                    .getSingleResult();
                long productos = em.createQuery("SELECT COUNT(p) FROM Producto p", Long.class)
                    .getSingleResult();
                if (categorias == 0 && productos == 0) DemoUnidad3.sembrar(em);
                tx.commit();
            } catch (RuntimeException error) {
                if (tx.isActive()) tx.rollback();
                throw error;
            }
        }
    }

    private static void mostrar(EntityManagerFactory emf) {
        var ventana = new JFrame("Embutidos La Vienesa | Examen de Persistencia de Datos");
        var pestanas = new JTabbedPane();
        pestanas.addTab("CRUD de productos", new ProductoPanel(new ProductoRepository(emf), "PostgreSQL"));
        pestanas.addTab("Consultas JPQL", new PanelConsulta(emf, false));
        pestanas.addTab("Filtro, orden y paginación", new PanelConsulta(emf, true));
        ventana.setContentPane(pestanas);
        ventana.setSize(1080, 680);
        ventana.setLocationRelativeTo(null);
        ventana.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        ventana.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosed(java.awt.event.WindowEvent e) { emf.close(); }
        });
        ventana.setVisible(true);
    }

    private static final class PanelConsulta extends JPanel {
        private final EntityManagerFactory emf;
        private final boolean paginada;
        private final JComboBox<String> tipo = new JComboBox<>(new String[]{
            "Catálogo activo", "Ventas desde una fecha", "Productos más vendidos"});
        private final JLabel etiqueta = new JLabel();
        private final JTextField filtro = new JTextField(16);
        private final JTable tabla = new JTable();
        private final JLabel estado = new JLabel(" ");
        private final JButton anterior = new JButton("Anterior");
        private final JButton siguiente = new JButton("Siguiente");
        private String filtroAplicado;
        private int pagina;

        PanelConsulta(EntityManagerFactory emf, boolean paginada) {
            super(new BorderLayout(8, 8));
            this.emf = emf;
            this.paginada = paginada;
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            var controles = new JPanel();
            if (!paginada) controles.add(tipo);
            controles.add(etiqueta);
            controles.add(filtro);
            var ejecutar = new JButton(paginada ? "Aplicar filtro" : "Ejecutar");
            controles.add(ejecutar);
            add(controles, BorderLayout.NORTH);
            tabla.setFillsViewportHeight(true);
            add(new JScrollPane(tabla), BorderLayout.CENTER);
            var pie = new JPanel();
            if (paginada) {
                pie.add(anterior);
                pie.add(siguiente);
            }
            pie.add(estado);
            add(pie, BorderLayout.SOUTH);
            ejecutar.addActionListener(e -> ejecutar(filtro.getText().strip(), 0));
            filtro.addActionListener(e -> ejecutar.doClick());
            anterior.addActionListener(e -> ejecutar(filtroAplicado, pagina - 1));
            siguiente.addActionListener(e -> ejecutar(filtroAplicado, pagina + 1));
            tipo.addActionListener(e -> seleccionarConsulta());
            seleccionarConsulta();
        }

        private void seleccionarConsulta() {
            boolean ventas = tipo.getSelectedIndex() == 1;
            etiqueta.setText(paginada ? "Nombre contiene" : ventas ? "Desde (AAAA-MM-DD)" : "Categoría");
            filtro.setText(paginada ? "" : ventas ? "2026-11-01" : "Embutidos");
            ejecutar(filtro.getText(), 0);
        }

        private void ejecutar(String valor, int paginaSolicitada) {
            try (var em = emf.createEntityManager()) {
                List<Object[]> filas;
                String[] columnas;
                long total;
                if (paginada) {
                    var patron = "%" + valor.toLowerCase(java.util.Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                    var condicion = " FROM Producto p WHERE p.activo = true AND LOWER(p.nombre) LIKE :patron ESCAPE '!'";
                    total = em.createQuery("SELECT COUNT(p)" + condicion, Long.class)
                        .setParameter("patron", patron).getSingleResult();
                    int ultima = total == 0 ? 0 : (int) ((total - 1) / TAMANO);
                    paginaSolicitada = Math.min(paginaSolicitada, ultima);
                    filas = em.createQuery("SELECT p.nombre, p.precio, p.stock" + condicion
                        + " ORDER BY p.precio ASC, p.id ASC", Object[].class)
                        .setParameter("patron", patron).setFirstResult(paginaSolicitada * TAMANO)
                        .setMaxResults(TAMANO).getResultList();
                    columnas = new String[]{"Producto", "Precio (USD)", "Stock"};
                } else {
                    switch (tipo.getSelectedIndex()) {
                        case 1 -> {
                            filas = ConsultasU3.ventas(em, LocalDate.parse(valor).atStartOfDay(), 0, Integer.MAX_VALUE);
                            columnas = new String[]{"Factura", "Cliente", "Producto", "Cantidad"};
                        }
                        case 2 -> {
                            filas = ConsultasU3.demanda(em, valor, 0, Integer.MAX_VALUE);
                            columnas = new String[]{"Producto", "Unidades vendidas"};
                        }
                        default -> {
                            filas = ConsultasU3.catalogo(em, valor, 0, Integer.MAX_VALUE);
                            columnas = new String[]{"Producto", "Precio (USD)", "Conservación"};
                        }
                    }
                    total = filas.size();
                }
                var modelo = new DefaultTableModel(filas.toArray(Object[][]::new), columnas) {
                    @Override public boolean isCellEditable(int fila, int columna) { return false; }
                };
                tabla.setModel(modelo);
                filtroAplicado = valor;
                pagina = paginaSolicitada;
                anterior.setEnabled(pagina > 0);
                siguiente.setEnabled((pagina + 1L) * TAMANO < total);
                estado.setText(paginada
                    ? (total == 0 ? "Sin resultados" : "Página " + (pagina + 1) + " de "
                        + ((total + TAMANO - 1) / TAMANO) + "  |  " + total + " productos")
                        + "  |  Precio ascendente  |  5 por página"
                    : total + " resultados");
            } catch (java.time.format.DateTimeParseException e) {
                JOptionPane.showMessageDialog(this, "Escribe una fecha válida como 2026-11-01.");
            } catch (RuntimeException e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Error de consulta", JOptionPane.ERROR_MESSAGE);
            }
        }
    }
}
