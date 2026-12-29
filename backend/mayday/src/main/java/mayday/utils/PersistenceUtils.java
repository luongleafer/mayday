package mayday.utils;

import java.sql.SQLException;
import org.hibernate.exception.ConstraintViolationException;

/** Nhan dien loi trung du lieu tu chuoi nguyen nhan cua exception JDBC/Hibernate. */
public final class PersistenceUtils {
    private PersistenceUtils() {
    }

    public static boolean isUniqueConstraintViolation(Throwable throwable) {
        return hasSqlState(throwable, "23505");
    }

    public static boolean isForeignKeyViolation(Throwable throwable) {
        return hasSqlState(throwable, "23503");
    }

    private static boolean hasSqlState(Throwable throwable, String sqlState) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ConstraintViolationException violation) {
                return sqlState.equals(violation.getSQLState());
            }
            if (current instanceof SQLException sqlException && sqlState.equals(sqlException.getSQLState())) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
