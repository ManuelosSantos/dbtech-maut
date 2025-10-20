package de.htwberlin.dbtech.aufgaben.ue02;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import de.htwberlin.dbtech.exceptions.DataException;

/**
 * Die Klasse realisiert die Mautverwaltung.
 * 
 * @author Patrick Dohmeier
 */
public class MautVerwaltungImpl implements IMautVerwaltung {

	private static final Logger L = LoggerFactory.getLogger(MautVerwaltungImpl.class);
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
	public String getStatusForOnBoardUnit(long fzg_id) {
		// TODO Auto-generated method stub (Noch kommentieren)
		PreparedStatement ps = null;
		ResultSet rs = null;
		String query = "Select status FROM FAHRZEUGGERAT f WHERE f.FZG_ID = ?";
		String result ="";
		try {
			ps = getConnection().prepareStatement(query);
			ps.setLong(1, fzg_id);
			rs = ps.executeQuery();

			if(rs.next()) {
			result = rs.getString("status");
			}

		} catch (SQLException | NullPointerException e){
			throw new RuntimeException(e);
		}
        return result;
    }

	@Override
	public int getUsernumber(int maut_id) {
		// TODO Auto-generated method stub
		debugChain(maut_id);
		final String sql =
				"SELECT n.NUTZER_ID " +
						"FROM NUTZER n " +
						"JOIN RECHNUNG r ON r.NUTZER_ID = n.NUTZER_ID " +
						"JOIN POSITION p ON p.R_ID = r.R_ID " +
						"WHERE p.MAUT_ID = ? " +
						"FETCH FIRST 1 ROWS ONLY";

		try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
			ps.setInt(1, maut_id);                   // hier ist der Parametertyp int
			try (ResultSet rs = ps.executeQuery()) {
				return rs.next() ? rs.getInt("nutzer_id") : 0;
			}
		} catch (SQLException | NullPointerException e) {
			throw new RuntimeException("getUserIdByMautId(" + maut_id + ") fehlgeschlagen", e);
		}
	}
	private void debugChain(int maut_id) {
		try {
			try (PreparedStatement ps = getConnection().prepareStatement(
					"SELECT COUNT(*) FROM MAUTERHEBUNG WHERE MAUT_ID = ?")) {
				ps.setInt(1, maut_id);
				try (ResultSet rs = ps.executeQuery()) { rs.next();
					System.out.println("MAUTERHEBUNG hits=" + rs.getInt(1));
				}
			}
			try (PreparedStatement ps = getConnection().prepareStatement(
					"SELECT COUNT(*) FROM POSITION WHERE MAUT_ID = ?")) {
				ps.setInt(1, maut_id);
				try (ResultSet rs = ps.executeQuery()) { rs.next();
					System.out.println("POSITION hits=" + rs.getInt(1));
				}
			}
			try (PreparedStatement ps = getConnection().prepareStatement(
					"SELECT COUNT(*) FROM RECHNUNG r JOIN POSITION p ON p.R_ID = r.R_ID WHERE p.MAUT_ID = ?")) {
				ps.setInt(1, maut_id);
				try (ResultSet rs = ps.executeQuery()) { rs.next();
					System.out.println("RECHNUNG via POSITION hits=" + rs.getInt(1));
				}
			}
			try (PreparedStatement ps = getConnection().prepareStatement(
					"SELECT COUNT(*) FROM NUTZER n JOIN RECHNUNG r ON r.NUTZER_ID = n.NUTZER_ID " +
							"JOIN POSITION p ON p.R_ID = r.R_ID WHERE p.MAUT_ID = ?")) {
				ps.setInt(1, maut_id);
				try (ResultSet rs = ps.executeQuery()) { rs.next();
					System.out.println("NUTZER via Kette hits=" + rs.getInt(1));
				}
			}
		} catch (SQLException e) {
			e.printStackTrace();
		}
	}

	@Override
	public void registerVehicle(long fz_id, int sskl_id, int nutzer_id, String kennzeichen, String fin, int achsen,
			int gewicht, String zulassungsland) {
		// TODO Auto-generated method stub
		PreparedStatement ps = null;
		ResultSet rs = null;
		String query = "INSERT INTO Fahrzeug (\n" +
				"    fz_id,\n" +
				"    sskl_id,\n" +
				"    nutzer_id,\n" +
				"    kennzeichen,\n" +
				"    fin,\n" +
				"    achsen,\n" +
				"    gewicht,\n" +
				"    anmeldedatum,\n" +
				"    abmeldedatum,\n" +
				"    zulassungsland\n" +
				") VALUES (\n" +
				"    ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, NULL, ?\n" +
				")";
		try {
			ps = getConnection().prepareStatement(query);
			ps.setLong(1, fz_id);
			ps.setInt(2, sskl_id);
			ps.setInt(3, nutzer_id);
			ps.setString(4, kennzeichen);
			ps.setString(5, fin);
			ps.setInt(6, achsen);
			ps.setInt(7, gewicht);
			ps.setString(8, zulassungsland);

			int rowsInserted = ps.executeUpdate(); // INSERT → executeUpdate()

			if (rowsInserted > 0) {
				System.out.println("Fahrzeug erfolgreich registriert!");
			} else {
				System.out.println("Fahrzeug konnte nicht registriert werden.");
			}

		} catch (SQLException | NullPointerException e) {
			throw new RuntimeException("Fehler beim Registrieren des Fahrzeugs", e);
		} finally {
			try {
				if (ps != null) ps.close();
			} catch (SQLException ignore) {}
		}

	}

	@Override
	public void updateStatusForOnBoardUnit(long fzg_id, String status) {
		// TODO Auto-generated method stub
		final String sql = "UPDATE FAHRZEUGGERAT SET STATUS = ? WHERE FZG_ID = ?";

		try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
			ps.setString(1, status);   // z.B. "inactive"
			ps.setLong(2, fzg_id);

			int rows = ps.executeUpdate();
			if (rows == 0) {
				throw new IllegalStateException("Kein Fahrzeuggerät mit FZG_ID=" + fzg_id + " gefunden.");
			}

			// Wenn AutoCommit bei deiner Connection deaktiviert ist:
			// getConnection().commit();

		} catch (SQLException | NullPointerException e) {
			throw new RuntimeException("Fehler beim Aktualisieren des Geräte-Status (FZG_ID=" + fzg_id + ")", e);
		}
	}

	@Override
	public void deleteVehicle(long fz_id) {
		// TODO Auto-generated method stub
		final String delGeraet = "DELETE FROM FAHRZEUGGERAT WHERE FZ_ID = ?";
		final String delFzg    = "DELETE FROM FAHRZEUG WHERE FZ_ID = ?";

		Connection con = getConnection();
		boolean oldAutoCommit = true;
		try {
			oldAutoCommit = con.getAutoCommit();
			if (!oldAutoCommit) {
				// in einer Transaktion bleiben; optional Savepoint setzen
			}

			// 1) Kindtabelle löschen (falls vorhanden)
			try (PreparedStatement ps = con.prepareStatement(delGeraet)) {
				ps.setLong(1, fz_id);
				ps.executeUpdate(); // egal wie viele – kann 0 sein
			}

			// 2) Fahrzeug löschen (muss 1 sein, sonst gab's das FZ nicht)
			int rows;
			try (PreparedStatement ps = con.prepareStatement(delFzg)) {
				ps.setLong(1, fz_id);
				rows = ps.executeUpdate();
			}

			if (rows == 0) {
				throw new IllegalStateException("Kein Fahrzeug mit FZ_ID=" + fz_id + " gefunden.");
			}

			if (!oldAutoCommit) con.commit();

		} catch (SQLException | NullPointerException e) {
			try { if (!oldAutoCommit) con.rollback(); } catch (Exception ignore) {}
			throw new RuntimeException("Fehler beim Löschen des Fahrzeugs (FZ_ID=" + fz_id + ")", e);
		}
	}

	@Override
	public List<Mautabschnitt> getTrackInformations(String abschnittstyp) {
		// TODO Auto-generated method stub
		final String sql = """
        SELECT 
            ABSCHNITTS_ID  AS ID,
            ABSCHNITTSTYP  AS TYP,
            NAME           AS NAME,
            LAENGE         AS LAENGE
        FROM MAUTABSCHNITT
        WHERE ABSCHNITTSTYP = ?
        """;

		List<Mautabschnitt> result = new ArrayList<>();

		try (PreparedStatement ps = getConnection().prepareStatement(sql)) {
			ps.setString(1, abschnittstyp); // z.B. "B13"
			try (ResultSet rs = ps.executeQuery()) {
				while (rs.next()) {
					Mautabschnitt m = new Mautabschnitt();
					m.setAbschnitts_id(rs.getInt("ID"));           // NUMBER(6,0)
					m.setAbschnittstyp(rs.getString("TYP"));       // VARCHAR2(10)
					m.setName(rs.getString("NAME"));               // VARCHAR2(100)
					// LAENGE ist NUMBER(8,2) → besser BigDecimal oder double:
					try {
						m.setLaenge(rs.getInt("LAENGE"));   // falls dein Modell BigDecimal hat
					} catch (SQLException ignore) {
						// fallback, falls dein Setter int/double erwartet:
						// m.setLaenge(rs.getDouble("LAENGE"));
					}
					result.add(m);
				}
			}
		} catch (SQLException | NullPointerException e) {
			throw new RuntimeException("Fehler beim Laden der Mautabschnitte für Typ=" + abschnittstyp, e);
		}

		return result; // nie null

}
}
