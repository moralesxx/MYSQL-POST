/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */

package mysql_postgre_project;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.swing.JOptionPane;


public class DB_Sincronizar {

    public static void sincronizar() {
        try (Connection mysqlConn = DB_CONEXION.getMySQLConn();
             Connection postgresConn = DB_CONEXION.getPostgresConn()) {

            // === 1. Cargar todos los registros ===
            ResultSet mysqlRs = mysqlConn.prepareStatement("SELECT * FROM TRABAJADOR").executeQuery();
            ResultSet postgresRs = postgresConn.prepareStatement("SELECT * FROM TRABAJADOR").executeQuery();

            // Guardar datos en memoria (Map clave=dpi, valor=registro)
            java.util.Map<String, java.util.Map<String, Object>> mysqlData = new java.util.HashMap<>();
            java.util.Map<String, java.util.Map<String, Object>> postgresData = new java.util.HashMap<>();

            while (mysqlRs.next()) {
                mysqlData.put(mysqlRs.getString("dpi"), rowToMap(mysqlRs));
            }
            while (postgresRs.next()) {
                postgresData.put(postgresRs.getString("dpi"), rowToMap(postgresRs));
            }

            // === 2. Insertar/Actualizar en Postgres lo que cambió en MySQL ===
            for (String dpi : mysqlData.keySet()) {
                if (!postgresData.containsKey(dpi)) {
                    insertar(postgresConn, mysqlData.get(dpi)); // Nuevo en MySQL → Insertar en Postgres
                } else {
                    actualizarSiEsNecesario(postgresConn, mysqlData.get(dpi), postgresData.get(dpi), "POSTGRES");
                }
            }

            // === 3. Insertar/Actualizar en MySQL lo que cambió en Postgres ===
            for (String dpi : postgresData.keySet()) {
                if (!mysqlData.containsKey(dpi)) {
                    insertar(mysqlConn, postgresData.get(dpi)); // Nuevo en Postgres → Insertar en MySQL
                } else {
                    actualizarSiEsNecesario(mysqlConn, postgresData.get(dpi), mysqlData.get(dpi), "MYSQL");
                }
            }

            // === 4. Borrar registros que no existen en la otra base ===
            for (String dpi : mysqlData.keySet()) {
                if (!postgresData.containsKey(dpi)) {
                    eliminar(mysqlConn, dpi); // Existe en MySQL pero no en Postgres → eliminar de MySQL
                }
            }
            for (String dpi : postgresData.keySet()) {
                if (!mysqlData.containsKey(dpi)) {
                    eliminar(postgresConn, dpi); // Existe en Postgres pero no en MySQL → eliminar de Postgres
                }
            }

            JOptionPane.showMessageDialog(null, "✅ Sincronización bidireccional completada.");

        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "❌ Error en sincronización: " + e.getMessage());
        }
    }

    // Convierte un ResultSet en un Map
    private static java.util.Map<String, Object> rowToMap(ResultSet rs) throws SQLException {
        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("dpi", rs.getString("dpi"));
        map.put("primerNombre", rs.getString("primerNombre"));
        map.put("segundoNombre", rs.getString("segundoNombre"));
        map.put("primerApellido", rs.getString("primerApellido"));
        map.put("segundoApellido", rs.getString("segundoApellido"));
        map.put("direccion", rs.getString("direccion"));
        map.put("telefonoCasa", rs.getString("telefonoCasa"));
        map.put("telefonoMovil", rs.getString("telefonoMovil"));
        map.put("salarioBase", rs.getBigDecimal("salarioBase"));
        map.put("bonificacion", rs.getBigDecimal("bonificacion"));
        map.put("ultimaModificacion", rs.getTimestamp("ultimaModificacion"));
        return map;
    }

    // Insertar un registro
    private static void insertar(Connection conn, java.util.Map<String, Object> row) throws SQLException {
        String sql = "INSERT INTO TRABAJADOR (dpi, primerNombre, segundoNombre, primerApellido, segundoApellido, direccion, telefonoCasa, telefonoMovil, salarioBase, bonificacion, ultimaModificacion) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setString(1, (String) row.get("dpi"));
        ps.setString(2, (String) row.get("primerNombre"));
        ps.setString(3, (String) row.get("segundoNombre"));
        ps.setString(4, (String) row.get("primerApellido"));
        ps.setString(5, (String) row.get("segundoApellido"));
        ps.setString(6, (String) row.get("direccion"));
        ps.setString(7, (String) row.get("telefonoCasa"));
        ps.setString(8, (String) row.get("telefonoMovil"));
        ps.setBigDecimal(9, (java.math.BigDecimal) row.get("salarioBase"));
        ps.setBigDecimal(10, (java.math.BigDecimal) row.get("bonificacion"));
        ps.setTimestamp(11, (java.sql.Timestamp) row.get("ultimaModificacion"));
        ps.executeUpdate();
    }

    // Actualizar si la versión es más reciente
    private static void actualizarSiEsNecesario(Connection conn, java.util.Map<String, Object> fuente, java.util.Map<String, Object> destino, String destinoNombre) throws SQLException {
        java.sql.Timestamp fuenteTS = (java.sql.Timestamp) fuente.get("ultimaModificacion");
        java.sql.Timestamp destinoTS = (java.sql.Timestamp) destino.get("ultimaModificacion");

        if (fuenteTS.after(destinoTS)) {
            String sql = "UPDATE TRABAJADOR SET primerNombre=?, segundoNombre=?, primerApellido=?, segundoApellido=?, direccion=?, telefonoCasa=?, telefonoMovil=?, salarioBase=?, bonificacion=?, ultimaModificacion=? WHERE dpi=?";
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, (String) fuente.get("primerNombre"));
            ps.setString(2, (String) fuente.get("segundoNombre"));
            ps.setString(3, (String) fuente.get("primerApellido"));
            ps.setString(4, (String) fuente.get("segundoApellido"));
            ps.setString(5, (String) fuente.get("direccion"));
            ps.setString(6, (String) fuente.get("telefonoCasa"));
            ps.setString(7, (String) fuente.get("telefonoMovil"));
            ps.setBigDecimal(8, (java.math.BigDecimal) fuente.get("salarioBase"));
            ps.setBigDecimal(9, (java.math.BigDecimal) fuente.get("bonificacion"));
            ps.setTimestamp(10, (java.sql.Timestamp) fuente.get("ultimaModificacion"));
            ps.setString(11, (String) fuente.get("dpi"));
            ps.executeUpdate();
            System.out.println("Registro actualizado en " + destinoNombre + ": " + fuente.get("dpi"));
        }
    }

    // Eliminar un registro
    private static void eliminar(Connection conn, String dpi) throws SQLException {
        String sql = "DELETE FROM TRABAJADOR WHERE dpi=?";
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setString(1, dpi);
        ps.executeUpdate();
    }
}
