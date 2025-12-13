package de.htwberlin.dbtech.aufgaben.ue03;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;

import de.htwberlin.dbtech.exceptions.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Die Klasse realisiert den AusleiheService.
 * 
 * @author Patrick Dohmeier
 */
public class MautServiceImpl implements IMautService {

	private static final Logger L = LoggerFactory.getLogger(MautServiceImpl.class);
	private Connection connection;

	@Override
	public void setConnection(Connection connection) {
		this.connection = connection;
	}

	private Connection getConnection() {
		if (connection == null) {
			throw new DataException("Connection not set");
		}
		return connection;
	}

	@Override
	public void berechneMaut(int mautAbschnitt, int achszahl, String kennzeichen)
			throws UnkownVehicleException, InvalidVehicleDataException, AlreadyCruisedException {
		// TODO Auto-generated method stub
        L.info("berechneMaut: abschnitt={}, achsen={}, kennzeichen={}", mautAbschnitt, achszahl, kennzeichen);

        try {
            boolean istAutomatik = isFahrzeugImAutomatikverfahren(kennzeichen);
            boolean istManuell = isFahrzeugImManuellenVerfahren(kennzeichen);

            // 1. Fahrzeug bekannt?
            if (!istAutomatik && !istManuell) {
                throw new UnkownVehicleException("Fahrzeug nicht gefunden oder nicht zuordenbar");
            }

            // 2. Achsenprüfung vor Verfahrenslogik
            if (istAutomatik) {
                pruefeAchsenAutomatik(kennzeichen, achszahl);
            } else {
                pruefeAchsenManuell(kennzeichen, achszahl, mautAbschnitt);
            }

            // 3. Verfahrensspezifische Logik
            if (istAutomatik) {
                BigDecimal laengeInMeter = getAbschnittLaengeInMeter(mautAbschnitt);
                BigDecimal kostenProKm = getKostenProKm(kennzeichen, achszahl);
                BigDecimal laengeInKm = laengeInMeter.divide(new BigDecimal(1000), 10, RoundingMode.HALF_UP);
                BigDecimal kostenEuro = kostenProKm.divide(new BigDecimal(100), 10, RoundingMode.HALF_UP).multiply(laengeInKm);
                BigDecimal kostenGerundet = kostenEuro.setScale(2, RoundingMode.HALF_UP);
                speichereMauterhebung(mautAbschnitt, kennzeichen, achszahl, kostenGerundet);
            } else {
                // Manuelles Verfahren: Prüfen ob offene Buchung existiert
                if (!hatOffeneBuchung(kennzeichen, mautAbschnitt)) {
                    throw new AlreadyCruisedException("Strecke wurde bereits befahren");
                }
                schliesseBuchung(kennzeichen, mautAbschnitt);
            }
        } catch (SQLException e) {
            L.error("SQL-Fehler", e);
            throw new DataException(e);
        }
    }

    private boolean isFahrzeugImAutomatikverfahren(String kennzeichen) throws SQLException {
        String sql = "SELECT 1 FROM FAHRZEUG f JOIN FAHRZEUGGERAT g ON f.FZ_ID = g.FZ_ID " +
                "WHERE f.KENNZEICHEN = ? AND f.ABMELDEDATUM IS NULL AND g.STATUS = 'active' " +
                "FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean isFahrzeugImManuellenVerfahren(String kennzeichen) throws SQLException {
        // Prüft nur ob eine offene Buchung (B_ID = 1) existiert
        String sql = "SELECT 1 FROM BUCHUNG WHERE KENNZEICHEN = ? AND B_ID = 1 FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }


    private void pruefeAchsenAutomatik(String kennzeichen, int erwarteteAchsen) throws SQLException, InvalidVehicleDataException {
        int echteAchsen = getFahrzeugAchsen(kennzeichen);
        if (echteAchsen < erwarteteAchsen) {
            throw new InvalidVehicleDataException("Achsenzahl passt nicht (Automatik). Ist=" + echteAchsen + " Erwartet=" + erwarteteAchsen);
        }
    }

    private void pruefeAchsenManuell(String kennzeichen, int tatsaechlicheAchsen, int mautAbschnitt) throws SQLException, InvalidVehicleDataException {
        int gebuchteAchsen = getGebuchteAchsen(kennzeichen, mautAbschnitt);
        if (gebuchteAchsen == -1) {
            throw new InvalidVehicleDataException("Keine Buchung für diesen Abschnitt gefunden");
        }
        // Prüfung: gebuchte Achsen müssen >= tatsächliche Achsen sein
        if (gebuchteAchsen != tatsaechlicheAchsen) {
            // Sonderfall: >= 5 Achsen zählen als gleiche Gruppe
            if (!(tatsaechlicheAchsen >= 5 && gebuchteAchsen >= 5)) {
                throw new InvalidVehicleDataException("Gebuchte Achszahl (" + gebuchteAchsen + ") stimmt nicht mit tatsächlicher (" + tatsaechlicheAchsen + ") überein");
            }
        }
    }

    private int getFahrzeugAchsen(String kennzeichen) throws SQLException {
        String sql = "SELECT ACHSEN FROM FAHRZEUG WHERE KENNZEICHEN = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt("ACHSEN");
                }
                return -1;
            }
        }
    }

    private int getGebuchteAchsen(String kennzeichen, int mautAbschnitt) throws SQLException {
        String sql = "SELECT m.ACHSZAHL FROM BUCHUNG b JOIN MAUTKATEGORIE m ON b.KATEGORIE_ID = m.KATEGORIE_ID " +
                "WHERE b.KENNZEICHEN = ? AND b.ABSCHNITTS_ID = ? ORDER BY b.BUCHUNG_ID DESC FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            ps.setInt(2, mautAbschnitt);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String achszahlStr = rs.getString("ACHSZAHL");
                    String numOnly = achszahlStr.replaceAll("[^0-9]", "");
                    return Integer.parseInt(numOnly);
                }
                return -1;
            }
        }
    }

    private BigDecimal getAbschnittLaengeInMeter(int mautAbschnitt) throws SQLException {
        String sql = "SELECT LAENGE FROM MAUTABSCHNITT WHERE ABSCHNITTS_ID = ?";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, mautAbschnitt);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("LAENGE");
                }
                throw new SQLException("Abschnitt nicht gefunden: " + mautAbschnitt);
            }
        }
    }

    private BigDecimal getKostenProKm(String kennzeichen, int achszahl) throws SQLException {
        String sql = "SELECT m.MAUTSATZ_JE_KM FROM MAUTKATEGORIE m " +
                "JOIN FAHRZEUG f ON f.SSKL_ID = m.SSKL_ID " +
                "WHERE f.KENNZEICHEN = ? AND TRIM(REPLACE(REPLACE(m.ACHSZAHL, '>', ''), '=', '')) = TO_CHAR(?)";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            ps.setInt(2, achszahl);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getBigDecimal("MAUTSATZ_JE_KM");
                }
                throw new SQLException("Mautsatz nicht gefunden für: " + kennzeichen);
            }
        }
    }

    private void speichereMauterhebung(int mautAbschnitt, String kennzeichen, int achszahl, BigDecimal betrag) throws SQLException {
        String sql = "INSERT INTO MAUTERHEBUNG (MAUT_ID, ABSCHNITTS_ID, FZG_ID, KATEGORIE_ID, BEFAHRUNGSDATUM, KOSTEN) " +
                "SELECT (SELECT NVL(MAX(MAUT_ID),0)+1 FROM MAUTERHEBUNG), ?, " +
                "(SELECT FZG_ID FROM FAHRZEUGGERAT WHERE FZ_ID = (SELECT FZ_ID FROM FAHRZEUG WHERE KENNZEICHEN = ?) AND STATUS = 'active'), " +
                "(SELECT KATEGORIE_ID FROM MAUTKATEGORIE m JOIN FAHRZEUG f ON m.SSKL_ID = f.SSKL_ID WHERE f.KENNZEICHEN = ? AND TRIM(REPLACE(REPLACE(m.ACHSZAHL, '>', ''), '=', '')) = TO_CHAR(?)), " +
                "CURRENT_TIMESTAMP, ? FROM DUAL";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setInt(1, mautAbschnitt);
            ps.setString(2, kennzeichen);
            ps.setString(3, kennzeichen);
            ps.setInt(4, achszahl);
            ps.setBigDecimal(5, betrag);
            ps.executeUpdate();
        }
    }




    private boolean hatOffeneBuchung(String kennzeichen, int mautAbschnitt) throws SQLException {
        String sql = "SELECT 1 FROM BUCHUNG WHERE KENNZEICHEN = ? AND ABSCHNITTS_ID = ? AND B_ID = 1 FETCH FIRST 1 ROW ONLY";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            ps.setInt(2, mautAbschnitt);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void schliesseBuchung(String kennzeichen, int mautAbschnitt) throws SQLException {
        String sql = "UPDATE BUCHUNG SET B_ID = 3, BEFAHRUNGSDATUM = CURRENT_TIMESTAMP " +
                "WHERE KENNZEICHEN = ? AND ABSCHNITTS_ID = ? AND B_ID = 1";
        try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
            ps.setString(1, kennzeichen);
            ps.setInt(2, mautAbschnitt);
            ps.executeUpdate();
        }
    }
}
