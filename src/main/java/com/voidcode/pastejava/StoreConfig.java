package com.voidcode.pastejava;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.sql.DataSource;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

@Configuration
public class StoreConfig {

	/**
	 * SQLite metadata database opened as a single shared connection, mirroring the
	 * Go store's {@code db.SetMaxOpenConns(1)}. All access is serialized through
	 * the store's lock.
	 */
	@Bean
	public DataSource dataSource(AppProperties props) throws IOException {
		Path dir = Path.of(props.dataDir());
		Files.createDirectories(dir.resolve("files"));
		return new SingleConnectionDataSource("jdbc:sqlite:" + dir.resolve("metadata.db"), true);
	}

}
