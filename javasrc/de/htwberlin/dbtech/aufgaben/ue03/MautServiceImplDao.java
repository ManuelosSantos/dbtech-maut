package de.htwberlin.dbtech.aufgaben.ue03;

import de.htwberlin.dbtech.exceptions.AlreadyCruisedException;
import de.htwberlin.dbtech.exceptions.InvalidVehicleDataException;
import de.htwberlin.dbtech.exceptions.UnkownVehicleException;

import java.sql.Connection;
import java.sql.SQLException;

public class MautServiceImplDao implements IMautService {
    private final IMautDao mautDao;

    public MautServiceImplDao(IMautDao mautDao) {
        this.mautDao = mautDao;
    }

    @Override
    public void setConnection(Connection connection) {
        mautDao.setConnection(connection); // Connection gehört ins DAO
    }

    @Override
    public void berechneMaut(int mautAbschnitt, int achszahl, String kennzeichen)
            throws UnkownVehicleException, InvalidVehicleDataException, AlreadyCruisedException {
        try {
            Long vehicleId = mautDao.findVehicleIdByKennzeichen(kennzeichen);
            if (vehicleId == null) throw new UnkownVehicleException();

            int achsen = mautDao.getAchsen(vehicleId);
            int gewicht = mautDao.getGewicht(vehicleId);

            if (achsen != achszahl || gewicht <= 0) throw new InvalidVehicleDataException();

            if (mautDao.hasAlreadyCruised(vehicleId, mautAbschnitt)) throw new AlreadyCruisedException();

            int amount = mautDao.calculateTariff(mautAbschnitt, achsen, gewicht, kennzeichen);

            mautDao.persistCharge(vehicleId, mautAbschnitt, amount);
            mautDao.markAsCruised(vehicleId, mautAbschnitt);
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}
