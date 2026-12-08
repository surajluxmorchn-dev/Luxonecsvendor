package app.dao.impl;

import java.util.List;
import app.entity.*;
import app.dto.*;
import app.dao.*;
import app.mapper.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(readOnly = true)
@PropertySource("classpath:sql.properties")
public class EventArtistDaoImpl implements EventArtistDao {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EventDashboardRowMapper eventDashboardRowMapper;

    @Value("${events.individual.event.artist.list}")
    private String eventArtistListQuery;

    @Value("${events.individual.event.artist.find}")
    private String eventArtistFindQuery;

    @Value("${events.individual.event.artist.add}")
    private String eventArtistAddQuery;

    @Value("${events.individual.event.artist.update}")
    private String eventArtistUpdateQuery;

    @Value("${events.individual.event.artist.delete}")
    private String eventArtistDeleteQuery;

    @Override
    public List<EventArtist> findAll(String vendorId, String eventId) {
        String cleanEventId = (eventId == null || eventId.isBlank()) ? null : eventId;
        return jdbcTemplate.query(
                "SELECT x.* FROM event_artists x LEFT JOIN event e ON e.id = x.event_id " +
                "WHERE (x.vendor_id = ? OR e.vendor_id = ?) AND COALESCE(e.event_status, '') <> 'DELETED' " +
                "AND (? IS NULL OR x.event_id = ?) ORDER BY x.created_at DESC",
                eventDashboardRowMapper.eventArtistMapper(),
                vendorId, vendorId, cleanEventId, cleanEventId
        );
    }

    @Override
    public EventArtist findById(String vendorId, String eventId, Long id) {
        return jdbcTemplate.query(
                "SELECT x.* FROM event_artists x LEFT JOIN event e ON e.id = x.event_id " +
                "WHERE (x.vendor_id = ? OR e.vendor_id = ?) AND COALESCE(e.event_status, '') <> 'DELETED' AND x.id = ?",
                eventDashboardRowMapper.eventArtistMapper(),
                vendorId, vendorId, id)
                .stream()
                .findFirst()
                .orElse(null);
    }

    @Override
    @Transactional
    public int add(String vendorId, EventArtist entity) {
        String cleanEventId = (entity.getEventId() == null || entity.getEventId().isBlank()) ? null : entity.getEventId();
        return jdbcTemplate.update(
                "INSERT INTO event_artists (vendor_id, event_id, artist_name, artist_bio, artist_image, highlights, created_at, updated_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, NOW(), NOW())",
                vendorId,
                cleanEventId,
                entity.getArtistName(),
                entity.getArtistBio(),
                entity.getArtistImage(),
                entity.getHighlights()
        );
    }

    @Override
    @Transactional
    public int update(String vendorId, EventArtist entity) {
        return jdbcTemplate.update(
                "UPDATE event_artists x LEFT JOIN event e ON e.id = x.event_id " +
                "SET x.artist_name = ?, x.artist_bio = ?, x.artist_image = COALESCE(?, x.artist_image), x.highlights = ?, x.updated_at = NOW() " +
                "WHERE (x.vendor_id = ? OR e.vendor_id = ?) AND x.id = ?",
                entity.getArtistName(),
                entity.getArtistBio(),
                entity.getArtistImage(),
                entity.getHighlights(),
                vendorId,
                vendorId,
                entity.getId()
        );
    }

    @Override
    @Transactional
    public int delete(String vendorId, String eventId, Long id) {
        return jdbcTemplate.update(
                "DELETE x FROM event_artists x LEFT JOIN event e ON e.id = x.event_id WHERE (x.vendor_id = ? OR e.vendor_id = ?) AND x.id = ?",
                vendorId, vendorId, id
        );
    }

}

