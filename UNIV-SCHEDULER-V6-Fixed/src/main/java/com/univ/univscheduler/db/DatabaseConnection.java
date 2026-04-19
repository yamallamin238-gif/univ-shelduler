package com.univ.univscheduler.db;

import java.sql.*;
import java.util.Properties;

/**
 * UNIV-SCHEDULER — DatabaseConnection (corrigé)
 *
 * CORRECTION CRITIQUE : On ne garde plus de singleton.
 * Chaque appel à getConnection() retourne une connexion FRAÎCHE.
 * À utiliser dans un try-with-resources pour fermeture automatique.
 *
 * Cela élimine définitivement l'erreur :
 *   "No operations allowed after connection closed"
 */
public class DatabaseConnection {

    private static final String HOST     = "localhost";
    private static final int    PORT     = 3306;
    private static final String DATABASE = "univ_scheduler";
    private static final String USER     = "root";
    private static final String PASSWORD = "";

    private static final String URL =
            "jdbc:mysql://" + HOST + ":" + PORT + "/" + DATABASE
                    + "?useSSL=false"
                    + "&serverTimezone=Africa/Dakar"
                    + "&allowPublicKeyRetrieval=true"
                    + "&useUnicode=true"
                    + "&characterEncoding=UTF-8"
                    + "&connectTimeout=5000"
                    + "&socketTimeout=30000"
                    + "&rewriteBatchedStatements=true";

    static {
        try { Class.forName("com.mysql.cj.jdbc.Driver"); }
        catch (ClassNotFoundException e) { System.err.println("[DB] Driver manquant : " + e.getMessage()); }
    }

    /**
     * Retourne une connexion fraiche a chaque appel.
     * Utiliser OBLIGATOIREMENT dans try-with-resources :
     *   try (Connection conn = DatabaseConnection.getConnection()) { ... }
     */
    public static Connection getConnection() throws SQLException {
        Properties props = new Properties();
        props.setProperty("user",     USER);
        props.setProperty("password", PASSWORD);
        try {
            Connection conn = DriverManager.getConnection(URL, props);
            conn.setAutoCommit(true);
            return conn;
        } catch (SQLException e) {
            System.err.println("[DB] Connexion impossible : " + e.getMessage());
            throw e;
        }
    }

    /** Teste si la base est accessible. */
    public static boolean isConnected() {
        try (Connection c = getConnection()) {
            return c != null && c.isValid(2);
        } catch (Exception e) {
            return false;
        }
    }

    /** Execute SELECT avec gestion complete de la connexion. */
    @FunctionalInterface
    public interface ResultSetHandler<T> {
        T handle(ResultSet rs) throws SQLException;
    }

    public static <T> T query(String sql, ResultSetHandler<T> handler, Object... params) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) { return handler.handle(rs); }
        } catch (SQLException e) {
            System.err.println("[DB] Erreur requete : " + e.getMessage());
            return null;
        }
    }

    /** Execute INSERT/UPDATE/DELETE. Retourne lignes affectees ou -1 si erreur. */
    public static int update(String sql, Object... params) {
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            return ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[DB] Erreur update : " + e.getMessage());
            return -1;
        }
    }
}