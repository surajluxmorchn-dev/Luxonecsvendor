
package app.repository;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class VendorKycRepository {

    private final JdbcTemplate jdbcTemplate;

    @Value("${vendorKyc.save}")
    private String saveKycSql;

    public VendorKycRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public int saveKyc(
            String aadhaarNumberEncrypted,
            String aadhaarName,
            LocalDate dateOfBirth,
            String aadhaarFrontPath,
            String aadhaarBackPath,
            String panNumberEncrypted,
            String panName,
            String panDocumentPath) {

        return jdbcTemplate.update(
                saveKycSql,
                aadhaarNumberEncrypted,
                aadhaarName,
                dateOfBirth,
                aadhaarFrontPath,
                aadhaarBackPath,
                panNumberEncrypted,
                panName,
                panDocumentPath
        );
    }
}
