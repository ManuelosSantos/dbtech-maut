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

    // Cache für dynamisch geladene Buchungsstatus-IDs
    private Integer buchungStatusOffen = null;
    private Integer buchungStatusAbgeschlossen = null;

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

          L.info("mautAbschnitt: {}  achszahl: {}  kennzeichen: {}", mautAbschnitt, achszahl, kennzeichen);

                VehicleInfo vehicle = findVehicleByKennzeichen(kennzeichen);
                if (vehicle == null) {
                    throw new UnkownVehicleException();
                }

                boolean isAutomatic = vehicle.abmeldedatum == null && hasActiveFahrzeuggeraet(vehicle.fzgId);
                boolean hasOpenBooking = hasOpenBookingForVehicle(vehicle.fzgId);

                if (isAutomatic) {
                    validateAxes(vehicle.achsen, achszahl);
                    BigDecimal kosten = calculateTariffSimple(mautAbschnitt, vehicle.achsen, vehicle.gewicht);
                    executeInsertAndOptionalBookingUpdate(vehicle.fzgId, mautAbschnitt, kosten);
                    return;
                } else if (hasOpenBooking) {
                    validateAxesForManual(vehicle.achsen, achszahl);
                    if (isAlreadyCruised(vehicle.fzgId, mautAbschnitt)) {
                        throw new AlreadyCruisedException();
                    }
                    BigDecimal kosten = calculateTariffSimple(mautAbschnitt, vehicle.achsen, vehicle.gewicht);
                    executeInsertAndOptionalBookingUpdate(vehicle.fzgId, mautAbschnitt, kosten);
                    return;
                } else {
                    throw new UnkownVehicleException();
                }
            }

            private VehicleInfo findVehicleByKennzeichen(String kennzeichen) {
                String sql = "SELECT FZ_ID, ACHSEN, GEWICHT, ANMELDEDATUM, ABMELDEDATUM FROM FAHRZEUG WHERE UPPER(TRIM(KENNZEICHEN)) = UPPER(TRIM(?))";
                L.debug(sql + " param=" + kennzeichen);
                try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
                    ps.setString(1, kennzeichen);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            long fzgId = rs.getLong("FZ_ID");
                            int achsen = rs.getInt("ACHSEN");
                            int gewicht = rs.getInt("GEWICHT");
                            Date anmeldedatum = rs.getDate("ANMELDEDATUM");
                            Date abmeldedatum = rs.getDate("ABMELDEDATUM");
                            return new VehicleInfo(fzgId, achsen, gewicht, anmeldedatum, abmeldedatum);
                        } else {
                            return null;
                        }
                    }
                } catch (SQLException e) {
                    L.error("Fehler beim Lesen des Fahrzeugs", e);
                    throw new DataException(e);
                }
            }

            private boolean hasActiveFahrzeuggeraet(long fzgId) {
                String sql = "SELECT 1 FROM FAHRZEUGGERAET WHERE FZ_ID = ? AND UPPER(TRIM(STATUS)) = 'ACTIVE'";
                L.debug(sql);
                try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
                    ps.setLong(1, fzgId);
                    try (ResultSet rs = ps.executeQuery()) {
                        return rs.next();
                    }
                } catch (SQLException e) {
                    L.warn("Fehler beim Prüfen des Fahrzeugsgeraets (wird als nicht vorhanden interpretiert)", e);
                    return false;
                }
            }

            private boolean hasOpenBookingForVehicle(long fzgId) {
                String sql = "SELECT count(*) as cnt FROM BUCHUNG WHERE FZ_ID = ? AND B_ID = ?";
                L.debug(sql);
                try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
                    ps.setLong(1, fzgId);
                    ps.setInt(2, getBuchungStatusOffen());
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        return rs.getInt("cnt") > 0;
                    }
                } catch (SQLException e) {
                    L.error("Fehler beim Prüfen offener Buchungen", e);
                    throw new DataException(e);
                }
            }

            private void validateAxes(int registered, int provided) throws InvalidVehicleDataException {
                if (registered <= 4) {
                    if (provided != registered) {
                        throw new InvalidVehicleDataException();
                    }
                } else {
                    if (provided < 5) {
                        throw new InvalidVehicleDataException();
                    }
                }
            }

            private void validateAxesForManual(int registered, int provided) throws InvalidVehicleDataException {
                validateAxes(registered, provided);
            }

            private boolean isAlreadyCruised(long fzgId, int abschnittId) {
                String sql = "SELECT count(*) as cnt FROM MAUTERHEBUNG WHERE FZ_ID = ? AND ABSCHNITTS_ID = ?";
                L.debug(sql);
                try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
                    ps.setLong(1, fzgId);
                    ps.setInt(2, abschnittId);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        return rs.getInt("cnt") > 0;
                    }
                } catch (SQLException e) {
                    L.error("Fehler bei Prüfen bereits erhobener Maut", e);
                    throw new DataException(e);
                }
            }

            private void executeInsertAndOptionalBookingUpdate(long fzgId, int abschnittId, BigDecimal kosten) {
                Connection conn = getConnection();
                try {
                    boolean autoCommitSaved = conn.getAutoCommit();
                    conn.setAutoCommit(false);
                    insertMauterhebung(fzgId, abschnittId, kosten);
                    updateBuchungIfPresent(fzgId, abschnittId);
                    conn.commit();
                    try {
                        conn.setAutoCommit(autoCommitSaved);
                    } catch (SQLException e) {
                        L.warn("Konnte AutoCommit nicht wiederherstellen", e);
                    }
                } catch (SQLException e) {
                    try {
                        conn.rollback();
                    } catch (SQLException ex) {
                        L.error("Rollback fehlgeschlagen", ex);
                    }
                    L.error("SQL Fehler", e);
                    throw new DataException(e);
                }
            }

            private void insertMauterhebung(long fzgId, int abschnittId, BigDecimal kosten) {
                String sql = "INSERT INTO MAUTERHEBUNG (FZ_ID, ABSCHNITTS_ID, KOSTEN) VALUES (?, ?, ?)";
                L.debug(sql);
                try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
                    ps.setLong(1, fzgId);
                    ps.setInt(2, abschnittId);
                    ps.setBigDecimal(3, kosten.setScale(2, RoundingMode.HALF_UP));
                    ps.executeUpdate();
                } catch (SQLException e) {
                    L.error("Fehler beim Einfügen der Mauterhebung", e);
                    throw new DataException(e);
                }
            }

            private void updateBuchungIfPresent(long fzgId, int abschnittId) {
                String sql = "UPDATE BUCHUNG SET B_ID = ? WHERE FZ_ID = ? AND ABSCHNITTS_ID = ? AND B_ID <> ?";
                L.debug(sql);
                try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
                    ps.setInt(1, getBuchungStatusAbgeschlossen());
                    ps.setLong(2, fzgId);
                    ps.setInt(3, abschnittId);
                    ps.setInt(4, getBuchungStatusAbgeschlossen());
                    ps.executeUpdate();
                } catch (SQLException e) {
                    L.error("Fehler beim Aktualisieren der Buchung", e);
                    throw new DataException(e);
                }
            }

            private BigDecimal calculateTariffSimple(int abschnittId, int achsen, int gewicht) {
                double grundProAchse = 0.10;
                double gewichtFaktor = Math.max(1.0, gewicht / 1000.0);
                double kosten = achsen * grundProAchse * gewichtFaktor;
                return BigDecimal.valueOf(kosten).setScale(2, RoundingMode.HALF_UP);
            }

            private static class VehicleInfo {
                final long fzgId;
                final int achsen;
                final int gewicht;
                final Date anmeldedatum;
                final Date abmeldedatum;

                VehicleInfo(long fzgId, int achsen, int gewicht, Date anmeldedatum, Date abmeldedatum) {
                    this.fzgId = fzgId;
                    this.achsen = achsen;
                    this.gewicht = gewicht;
                    this.anmeldedatum = anmeldedatum;
                    this.abmeldedatum = abmeldedatum;
                }
            }
        }
