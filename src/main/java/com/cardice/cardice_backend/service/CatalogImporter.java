package com.cardice.cardice_backend.service;

import com.cardice.cardice_backend.repository.CatalogGameRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

/**
 * Fills the catalog from the BoardGameGeek "boardgames_ranks.csv" the first time the server starts with an
 * empty catalog. It runs in the background so the server is ready straight away. To import again, empty the
 * table catalog_game and restart.
 */
@Component
public class CatalogImporter implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CatalogImporter.class);
    private static final int BATCH = 2000;
    private static final String INSERT = "insert into catalog_game "
            + "(bgg_id, name, published_year, ranking, rating, users_rated, expansion) values (?, ?, ?, ?, ?, ?, ?)";

    private final CatalogGameRepository repository;
    private final JdbcTemplate jdbc;
    private final String csvPath;

    public CatalogImporter(CatalogGameRepository repository, JdbcTemplate jdbc,
                           @Value("${bgg.catalog-csv:}") String csvPath) {
        this.repository = repository;
        this.jdbc = jdbc;
        this.csvPath = csvPath == null ? "" : csvPath.trim();
    }

    @Override
    public void run(ApplicationArguments args) {
        if (csvPath.isEmpty() || repository.count() > 0) {
            return;
        }
        Path file = Path.of(csvPath);
        if (!Files.isReadable(file)) {
            log.warn("Game catalog not imported: {} was not found", file.toAbsolutePath());
            return;
        }
        Thread worker = new Thread(() -> importFile(file), "catalog-import");
        worker.setDaemon(true);
        worker.start();
    }

    private void importFile(Path file) {
        long start = System.currentTimeMillis();
        int total = 0;
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null || !header.startsWith("id,name,yearpublished")) {
                log.error("Game catalog not imported: unexpected CSV header");
                return;
            }
            log.info("Importing the game catalog from {} ...", file);
            List<Object[]> batch = new ArrayList<>(BATCH);
            String line;
            while ((line = reader.readLine()) != null) {
                Object[] row = toRow(split(line));
                if (row == null) {
                    continue;
                }
                batch.add(row);
                if (batch.size() == BATCH) {
                    flush(batch);
                    total += BATCH;
                    batch.clear();
                }
            }
            total += batch.size();
            flush(batch);
            log.info("Game catalog imported: {} games in {} s", total, (System.currentTimeMillis() - start) / 1000);
        } catch (IOException | RuntimeException e) {
            log.error("Game catalog import failed after {} games: {}", total, e.getMessage());
        }
    }

    private void flush(List<Object[]> rows) {
        if (!rows.isEmpty()) {
            jdbc.batchUpdate(INSERT, rows, rows.size(), (ps, row) -> {
                ps.setInt(1, (Integer) row[0]);
                ps.setString(2, (String) row[1]);
                setInt(ps, 3, (Integer) row[2]);
                setInt(ps, 4, (Integer) row[3]);
                if (row[4] == null) {
                    ps.setNull(5, Types.DOUBLE);
                } else {
                    ps.setDouble(5, (Double) row[4]);
                }
                setInt(ps, 6, (Integer) row[5]);
                ps.setBoolean(7, (Boolean) row[6]);
            });
        }
    }

    private static void setInt(java.sql.PreparedStatement ps, int index, Integer value) throws java.sql.SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setInt(index, value);
        }
    }

    /** Columns: id, name, yearpublished, rank, bayesaverage, average, usersrated, is_expansion, ... */
    static Object[] toRow(List<String> f) {
        if (f.size() < 8) {
            return null;
        }
        Integer id = parseInt(f.get(0));
        String name = f.get(1).trim();
        if (id == null || name.isEmpty()) {
            return null;
        }
        Integer year = parseInt(f.get(2));
        Integer rank = parseInt(f.get(3));
        Double average = parseDouble(f.get(5));
        return new Object[] {
                id,
                name.length() > 255 ? name.substring(0, 255) : name,
                year == null || year == 0 ? null : year,
                rank == null || rank == 0 ? null : rank,
                average == null || average == 0 ? null : average,
                parseInt(f.get(6)),
                "1".equals(f.get(7).trim())
        };
    }

    /** Splits one CSV line, understanding "quoted, fields" and "" as an escaped quote. */
    static List<String> split(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }

    private static Integer parseInt(String s) {
        try {
            return s == null || s.isBlank() ? null : Integer.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Double parseDouble(String s) {
        try {
            return s == null || s.isBlank() ? null : Double.valueOf(s.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
