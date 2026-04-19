package com.univ.univscheduler;

import com.univ.univscheduler.db.DatabaseConnection;

import java.sql.*;
import java.time.*;

public class ReservationUtils {

    /**
     * Vérifie s'il y a un conflit horaire pour une salle donnée.
     * Retourne true si conflit (chevauchement ou occupation existante).
     * Retourne false si le créneau est libre.
     *
     * Comportement :
     * - Si la nouvelle réservation commence exactement à la fin d'une existante → PAS DE CONFLIT
     * - Chevauchement même de 1 seconde → CONFLIT
     * - Gestion robuste des cas limites (précision TIME)
     */
    public static boolean aConflit(int salleId, LocalDate date, LocalTime heureDebut, int dureeMinutes) {
        if (dureeMinutes <= 0) return true;

        LocalDateTime debutPropose = LocalDateTime.of(date, heureDebut);
        LocalDateTime finPropose   = debutPropose.plusMinutes(dureeMinutes);

        String sql = """
            SELECT COUNT(*) AS nb_conflits
            FROM reservations_ponctuelles r
            WHERE r.salle_id = ?
              AND r.statut IN ('VALIDEE', 'EN_ATTENTE')
              AND r.date_reservation = ?
              AND r.heure_debut < ?
              AND r.heure_fin > ?
            """;

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, salleId);
            ps.setDate(2, Date.valueOf(date));
            ps.setTime(3, Time.valueOf(finPropose.toLocalTime()));
            ps.setTime(4, Time.valueOf(debutPropose.toLocalTime()));

            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt("nb_conflits") > 0;

        } catch (SQLException e) {
            System.err.println("[ReservationUtils] Erreur vérif conflit salle " + salleId + " : " + e.getMessage());
            // En cas d'erreur BD → on bloque pour éviter double réservation
            return true;
        }

        return false;
    }

    /**
     * Surcharge pratique quand on travaille directement avec LocalDateTime
     */
    public static boolean aConflit(int salleId, LocalDateTime debut, LocalDateTime fin) {
        if (debut == null || fin == null || !fin.isAfter(debut)) return true;
        long minutes = Duration.between(debut, fin).toMinutes();
        if (minutes <= 0) return true;
        return aConflit(salleId, debut.toLocalDate(), debut.toLocalTime(), (int) minutes);
    }
}
