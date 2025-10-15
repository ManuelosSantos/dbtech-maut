package de.htwberlin.dbtech.aufgaben.ue02;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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
		String query = "Select status FROM FAHRZEUGERAT f WHERE f.FZG_ID = ?";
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
		PreparedStatement ps = null;
		ResultSet rs = null;
		String query = "SELECT n.NUTZER_ID\n" +
				"    FROM Nutzer n\n" +
				"    JOIN Rechnung r ON n.NUTZER_ID = r.NUTZER_ID\n" +
				"    JOIN Position p ON r.R_ID = p.R_ID\n" +
				"    JOIN Mauterhebung m ON p.MAUT_ID = m.MAUT_ID\n" +
				"    WHERE m.MAUT_ID = ?";
		String result ="";
		try {
			ps = getConnection().prepareStatement(query);
			ps.setLong(1, maut_id);
			rs = ps.executeQuery();

			if(rs.next()) {
				result = rs.getString("nutzer_id");
			}

		} catch (SQLException | NullPointerException e){
			throw new RuntimeException(e);
		}
		return 0;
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

	}

	@Override
	public void deleteVehicle(long fz_id) {
		// TODO Auto-generated method stub

	}

	@Override
	public List<Mautabschnitt> getTrackInformations(String abschnittstyp) {
		// TODO Auto-generated method stub
		return null;
	}

}
