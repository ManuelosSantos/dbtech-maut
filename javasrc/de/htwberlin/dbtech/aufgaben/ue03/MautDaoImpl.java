package de.htwberlin.dbtech.aufgaben.ue03;

import java.math.BigDecimal;
import java.sql.*;

public class MautDaoImpl implements IMautDao {
    private Connection connection;

    @Override
    public void setConnection(Connection connection) {
        this.connection = connection;
    }

    @Override
    public boolean isFahrzeugImAutomatikverfahren(String kennzeichen) throws SQLException {
        String sql = "SELECT 1 FROM FAHRZEUG f JOIN FAHRZEUGGERAT g ON f.FZ_ID = g.FZ_ID " +
                "WHERE f.KENNZEICHEN = ? AND f.ABMELDEDATUM IS NULL AND g.STATUS = 'active' FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public boolean isFahrzeugImManuellenVerfahren(String kennzeichen) throws SQLException {
        String sql = "SELECT 1 FROM BUCHUNG WHERE KENNZEICHEN = ? AND B_ID = 1 FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public int getFahrzeugAchsen(String kennzeichen) throws SQLException {
        String sql = "SELECT ACHSEN FROM FAHRZEUG WHERE KENNZEICHEN = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt("ACHSEN") : -1;
            }
        }
    }

    @Override
    public int getGebuchteAchsen(String kennzeichen, int mautAbschnitt) throws SQLException {
        String sql = "SELECT m.ACHSZAHL FROM BUCHUNG b JOIN MAUTKATEGORIE m ON b.KATEGORIE_ID = m.KATEGORIE_ID " +
                "WHERE b.KENNZEICHEN = ? AND b.ABSCHNITTS_ID = ? ORDER BY b.BUCHUNG_ID DESC FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            ps.setInt(2, mautAbschnitt);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String achszahlStr = rs.getString("ACHSZAHL");
                    return Integer.parseInt(achszahlStr.replaceAll("[^0-9]", ""));
                }
                return -1;
            }
        }
    }

    @Override
    public BigDecimal getAbschnittLaengeInMeter(int mautAbschnitt) throws SQLException {
        String sql = "SELECT LAENGE FROM MAUTABSCHNITT WHERE ABSCHNITTS_ID = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, mautAbschnitt);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getBigDecimal("LAENGE");
                throw new SQLException("Abschnitt nicht gefunden: " + mautAbschnitt);
            }
        }
    }

    @Override
    public BigDecimal getKostenProKm(String kennzeichen, int achszahl) throws SQLException {
        String sql = "SELECT m.MAUTSATZ_JE_KM FROM MAUTKATEGORIE m JOIN FAHRZEUG f ON f.SSKL_ID = m.SSKL_ID " +
                "WHERE f.KENNZEICHEN = ? AND TRIM(REPLACE(REPLACE(m.ACHSZAHL, '>', ''), '=', '')) = TO_CHAR(?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            ps.setInt(2, achszahl);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getBigDecimal("MAUTSATZ_JE_KM");
                throw new SQLException("Mautsatz nicht gefunden für: " + kennzeichen);
            }
        }
    }

    @Override
    public void speichereMauterhebung(int mautAbschnitt, String kennzeichen, int achszahl, BigDecimal betrag) throws SQLException {
        String sql = "INSERT INTO MAUTERHEBUNG (MAUT_ID, ABSCHNITTS_ID, FZG_ID, KATEGORIE_ID, BEFAHRUNGSDATUM, KOSTEN) " +
                "SELECT (SELECT NVL(MAX(MAUT_ID),0)+1 FROM MAUTERHEBUNG), ?, " +
                "(SELECT FZG_ID FROM FAHRZEUGGERAT WHERE FZ_ID = (SELECT FZ_ID FROM FAHRZEUG WHERE KENNZEICHEN = ?) AND STATUS = 'active'), " +
                "(SELECT KATEGORIE_ID FROM MAUTKATEGORIE m JOIN FAHRZEUG f ON m.SSKL_ID = f.SSKL_ID WHERE f.KENNZEICHEN = ? AND TRIM(REPLACE(REPLACE(m.ACHSZAHL, '>', ''), '=', '')) = TO_CHAR(?)), " +
                "CURRENT_TIMESTAMP, ? FROM DUAL";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, mautAbschnitt);
            ps.setString(2, kennzeichen);
            ps.setString(3, kennzeichen);
            ps.setInt(4, achszahl);
            ps.setBigDecimal(5, betrag);
            ps.executeUpdate();
        }
    }

    @Override
    public boolean hatOffeneBuchung(String kennzeichen, int mautAbschnitt) throws SQLException {
        String sql = "SELECT 1 FROM BUCHUNG WHERE KENNZEICHEN = ? AND ABSCHNITTS_ID = ? AND B_ID = 1 FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            ps.setInt(2, mautAbschnitt);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Override
    public void schliesseBuchung(String kennzeichen, int mautAbschnitt) throws SQLException {
        String sql = "UPDATE BUCHUNG SET B_ID = 3, BEFAHRUNGSDATUM = CURRENT_TIMESTAMP WHERE KENNZEICHEN = ? AND ABSCHNITTS_ID = ? AND B_ID = 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            ps.setInt(2, mautAbschnitt);
            ps.executeUpdate();
        }
    }
}
