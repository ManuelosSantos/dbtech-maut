// Java
package de.htwberlin.dbtech.aufgaben.ue03;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class MautDaoImpl implements IMautDao {
    private Connection connection;

    @Override
    public void setConnection(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Long findVehicleIdByKennzeichen(String kennzeichen) throws SQLException {
        // Beispiel: SELECT fzg_id FROM fahrzeug WHERE kennzeichen = ?
        try (PreparedStatement ps = connection.prepareStatement("SELECT fzg_id FROM fahrzeug WHERE kennzeichen = ?")) {
            ps.setString(1, kennzeichen);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("fzg_id");
                return null;
            }
        }
    }

    @Override
    public int getAchsen(long vehicleId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT achsen FROM fahrzeug WHERE fzg_id = ?")) {
            ps.setLong(1, vehicleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("achsen");
                throw new SQLException("Fahrzeug nicht gefunden: " + vehicleId);
            }
        }
    }

    @Override
    public int getGewicht(long vehicleId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT gewicht FROM fahrzeug WHERE fzg_id = ?")) {
            ps.setLong(1, vehicleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("gewicht");
                throw new SQLException("Fahrzeug nicht gefunden: " + vehicleId);
            }
        }
    }

    @Override
    public boolean hasAlreadyCruised(long vehicleId, int abschnittId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT 1 FROM abgerechnet WHERE fzg_id = ? AND abschnitts_id = ?")) {
            ps.setLong(1, vehicleId);
            ps.setInt(2, abschnittId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public int calculateTariff(int abschnittId, int achsen, int gewicht, String kennzeichen) throws SQLException {
        // Beispiel: Berechnung kann eine einfache Abfrage oder Berechnung sein.
        // Hier nur ein Platzhalter: SELECT tarif FROM abschnitt WHERE abschnitts_id = ?
        try (PreparedStatement ps = connection.prepareStatement("SELECT tarif FROM mautabschnitt WHERE abschnitts_id = ?")) {
            ps.setInt(1, abschnittId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int base = rs.getInt("tarif");
                    // einfache Beispielrechnung
                    return base + (achsen - 2) * 10 + (gewicht / 1000) * 5;
                }
                throw new SQLException("Abschnitt nicht gefunden: " + abschnittId);
            }
        }
    }

    @Override
    public void persistCharge(long vehicleId, int abschnittId, int amount) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO abrechnung (fzg_id, abschnitts_id, betrag) VALUES (?, ?, ?)")) {
            ps.setLong(1, vehicleId);
            ps.setInt(2, abschnittId);
            ps.setInt(3, amount);
            ps.executeUpdate();
        }
    }

    @Override
    public void markAsCruised(long vehicleId, int abschnittId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO befahren (fzg_id, abschnitts_id) VALUES (?, ?)")) {
            ps.setLong(1, vehicleId);
            ps.setInt(2, abschnittId);
            ps.executeUpdate();
        }
    }
}
