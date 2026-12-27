package com.pgoogol.reels.reel;

import com.pgoogol.reels.domain.analysis.ContentType;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Słownik typów materiałów. Zmieniają go wyłącznie migracje. */
@Repository
@RequiredArgsConstructor
public class ContentTypeRepository {

    private final JdbcClient jdbcClient;

    public List<ContentType> findAll() {

        return jdbcClient.sql("select code, name from content_type order by code")
            .query(ContentType.class)
            .list();
    }
}
