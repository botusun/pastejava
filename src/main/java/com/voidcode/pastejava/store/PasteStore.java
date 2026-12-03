package com.voidcode.pastejava.store;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import com.voidcode.pastejava.AppProperties;
import com.voidcode.pastejava.model.AdminDashboard;
import com.voidcode.pastejava.model.AdminPaste;
import com.voidcode.pastejava.model.Paste;
import com.voidcode.pastejava.model.PasteOptions;
import com.voidcode.pastejava.support.PasteUtil;

@Repository
public class PasteStore {

	private static final Logger log = LoggerFactory.getLogger(PasteStore.class);

	private static final String SELECT_COLUMNS = """
			SELECT id, title, media_type, filename, content_path, created_at, expires_at, burn, language, password_hash
			FROM pastes""";

	private static final RowMapper<PasteRow> ROW_MAPPER = (rs, rowNum) -> mapRow(rs);

	private final Path dir;

	private final JdbcTemplate jdbc;

	private final ReentrantLock lock = new ReentrantLock();

	public PasteStore(AppProperties props, JdbcTemplate jdbc) throws IOException {
		this.dir = Path.of(props.dataDir());
		this.jdbc = jdbc;
		Files.createDirectories(dir.resolve("files"));
		initSchema();
	}

	private void initSchema() {
		jdbc.execute("""
				CREATE TABLE IF NOT EXISTS pastes (
				  id TEXT PRIMARY KEY,
				  title TEXT NOT NULL,
				  media_type TEXT NOT NULL,
				  filename TEXT NOT NULL DEFAULT '',
				  content_path TEXT NOT NULL,
				  created_at INTEGER NOT NULL,
				  expires_at INTEGER NOT NULL DEFAULT 0,
				  burn INTEGER NOT NULL DEFAULT 0,
				  language TEXT NOT NULL DEFAULT '',
				  password_hash TEXT NOT NULL DEFAULT ''
				)""");
		jdbc.execute("CREATE INDEX IF NOT EXISTS idx_pastes_created_at ON pastes(created_at DESC)");
		jdbc.execute("CREATE INDEX IF NOT EXISTS idx_pastes_expires_at ON pastes(expires_at)");
	}

	public Paste saveText(String title, String content, PasteOptions opts) {
		Paste paste = new Paste();
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		paste.setTitle(PasteUtil.sanitizeTitle(title));
		paste.setContent(PasteUtil.normalizeContent(content));
		paste.setMediaType("text/plain; charset=utf-8");
		paste.setLanguage(opts.language());
		paste.setPasswordHash(PasteUtil.hashPassword(opts.password()));
		paste.setCreatedAt(now);
		paste.setExpiresAt(now.plus(opts.ttl()));
		paste.setBurn(opts.burn());
		return save(paste, paste.getContent().getBytes(StandardCharsets.UTF_8));
	}

	public Paste saveFile(String title, String filename, String mediaType, byte[] data, PasteOptions opts) {
		if (title == null || title.isBlank()) {
			title = filename;
		}
		Paste paste = new Paste();
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		paste.setTitle(PasteUtil.sanitizeTitle(title));
		paste.setMediaType(mediaType);
		paste.setFilename(filename == null ? "" : filename.trim());
		paste.setLanguage(opts.language());
		paste.setPasswordHash(PasteUtil.hashPassword(opts.password()));
		paste.setCreatedAt(now);
		paste.setExpiresAt(now.plus(opts.ttl()));
		paste.setBurn(opts.burn());
		return save(paste, data);
	}

	private Paste save(Paste paste, byte[] content) {
		lock.lock();
		try {
			for (int attempt = 0; attempt < 8; attempt++) {
				String id = PasteUtil.generateId();
				String relPath = PasteUtil.contentRelPath(id);
				Path absPath = dir.resolve(relPath);
				if (Files.exists(absPath)) {
					continue;
				}
				try {
					Files.write(absPath, content);
				}
				catch (IOException ex) {
					throw new UncheckedIOException("write content file", ex);
				}
				paste.setId(id);
				try {
					insertMetadata(paste, relPath);
				}
				catch (DataAccessException ex) {
					deleteQuietly(absPath);
					if (isUniqueConstraintError(ex)) {
						continue;
					}
					throw ex;
				}
				if (!paste.isText()) {
					paste.setData(content);
				}
				return paste;
			}
			throw new IllegalStateException("unable to allocate paste id");
		}
		finally {
			lock.unlock();
		}
	}

	/**
	 * Loads a paste; when {@code shouldConsume} returns true for its metadata row,
	 * the paste is atomically deleted as part of the read (burn-after-read).
	 */
	public Paste get(String id, Predicate<PasteRow> shouldConsume) {
		PasteRow row;
		boolean consumed;
		lock.lock();
		try {
			row = getMetadata(id);
			if (row.expiresAtNanos() <= PasteRow.toNanos(Instant.now())) {
				throw new PasteNotFoundException();
			}
			consumed = shouldConsume.test(row);
			if (consumed) {
				deleteMetadata(id);
			}
		}
		finally {
			lock.unlock();
		}

		Path absPath = dir.resolve(row.contentPath());
		byte[] content;
		try {
			content = Files.readAllBytes(absPath);
		}
		catch (NoSuchFileException ex) {
			if (!consumed) {
				lock.lock();
				try {
					deleteMetadata(id);
				}
				finally {
					lock.unlock();
				}
			}
			throw new PasteNotFoundException();
		}
		catch (IOException ex) {
			throw new UncheckedIOException("read content file", ex);
		}

		if (consumed) {
			deleteQuietly(absPath);
		}

		Paste paste = row.toPaste();
		if (paste.isText()) {
			paste.setContent(new String(content, StandardCharsets.UTF_8));
		}
		else {
			paste.setData(content);
		}
		return paste;
	}

	public void deletePaste(String id) {
		lock.lock();
		try {
			PasteRow row;
			try {
				row = getMetadata(id);
			}
			catch (PasteNotFoundException ex) {
				return;
			}
			try {
				Files.deleteIfExists(dir.resolve(row.contentPath()));
			}
			catch (IOException ex) {
				throw new UncheckedIOException("delete content file", ex);
			}
			deleteMetadata(id);
		}
		finally {
			lock.unlock();
		}
	}

	public AdminDashboard adminDashboard(int limit) {
		lock.lock();
		try {
			Instant now = Instant.now();
			long nowNanos = PasteRow.toNanos(now);
			long expiring24hCutoff = PasteRow.toNanos(now.plus(Duration.ofHours(24)));

			List<PasteRow> rows = jdbc.query(SELECT_COLUMNS + " WHERE expires_at > ? ORDER BY created_at DESC",
					ROW_MAPPER, nowNanos);

			AdminDashboard dashboard = new AdminDashboard();
			for (PasteRow row : rows) {
				long sizeBytes = 0;
				try {
					sizeBytes = Files.size(dir.resolve(row.contentPath()));
				}
				catch (IOException ignored) {
				}
				Paste paste = row.toPaste();
				dashboard.getStats().tally(paste, sizeBytes, row.expiresAtNanos() <= expiring24hCutoff);
				if (dashboard.getPastes().size() < limit) {
					dashboard.getPastes().add(new AdminPaste(paste, sizeBytes));
				}
			}
			return dashboard;
		}
		finally {
			lock.unlock();
		}
	}

	public boolean isHealthy() {
		try {
			Integer result = jdbc.queryForObject("SELECT 1", Integer.class);
			Path filesDir = dir.resolve("files");
			return result != null && result == 1 && Files.isDirectory(filesDir) && Files.isWritable(filesDir);
		}
		catch (RuntimeException ex) {
			log.warn("health check failed: {}", ex.toString());
			return false;
		}
	}

	public void deleteExpired() {
		lock.lock();
		try {
			long cutoff = PasteRow.toNanos(Instant.now());
			List<String> paths = jdbc.queryForList("SELECT content_path FROM pastes WHERE expires_at <= ?",
					String.class, cutoff);
			for (String relPath : paths) {
				try {
					Files.deleteIfExists(dir.resolve(relPath));
				}
				catch (IOException ex) {
					throw new UncheckedIOException("delete expired content file " + relPath, ex);
				}
			}
			jdbc.update("DELETE FROM pastes WHERE expires_at <= ?", cutoff);
		}
		finally {
			lock.unlock();
		}
	}

	private void insertMetadata(Paste paste, String contentRelPath) {
		jdbc.update("""
				INSERT INTO pastes (id, title, media_type, filename, content_path, created_at, expires_at, burn, language, password_hash)
				VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
				paste.getId(),
				paste.getTitle(),
				paste.getContentType(),
				paste.getFilename(),
				contentRelPath,
				PasteRow.toNanos(paste.getCreatedAt()),
				PasteRow.toNanos(paste.getExpiresAt()),
				paste.isBurn() ? 1 : 0,
				paste.getLanguage(),
				paste.getPasswordHash());
	}

	private PasteRow getMetadata(String id) {
		try {
			return jdbc.queryForObject(SELECT_COLUMNS + " WHERE id = ? LIMIT 1", ROW_MAPPER, id);
		}
		catch (EmptyResultDataAccessException ex) {
			throw new PasteNotFoundException();
		}
	}

	private void deleteMetadata(String id) {
		jdbc.update("DELETE FROM pastes WHERE id = ?", id);
	}

	private static PasteRow mapRow(ResultSet rs) throws SQLException {
		return new PasteRow(
				rs.getString("id"),
				rs.getString("title"),
				rs.getString("media_type"),
				rs.getString("filename"),
				rs.getString("content_path"),
				rs.getLong("created_at"),
				rs.getLong("expires_at"),
				rs.getLong("burn") != 0,
				rs.getString("language"),
				rs.getString("password_hash"));
	}

	private static boolean isUniqueConstraintError(DataAccessException ex) {
		String message = String.valueOf(ex.getMostSpecificCause().getMessage());
		return message.contains("UNIQUE constraint failed") || message.contains("constraint failed");
	}

	private static void deleteQuietly(Path path) {
		try {
			Files.deleteIfExists(path);
		}
		catch (IOException ex) {
			log.warn("delete file {}: {}", path, ex.toString());
		}
	}

}
