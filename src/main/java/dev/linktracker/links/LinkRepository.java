package dev.linktracker.links;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.*;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class LinkRepository {
  private final JdbcClient jdbc;

  public LinkRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  public Optional<LinkRecord> insert(LinkRecord l) {
    return jdbc.sql(
            """
  INSERT INTO links(id,workspace_id,code,name,destination_url,utm_source,utm_medium,utm_campaign,active,expires_at,created_at)
  VALUES(:id,:workspace,:code,:name,:url,:source,:medium,:campaign,true,:expires,:created)
  ON CONFLICT(code) DO NOTHING RETURNING *
  """)
        .param("id", l.id())
        .param("workspace", l.workspaceId())
        .param("code", l.code())
        .param("name", l.name())
        .param("url", l.destinationUrl())
        .param("source", l.utmSource())
        .param("medium", l.utmMedium())
        .param("campaign", l.utmCampaign())
        .param("expires", l.expiresAt() == null ? null : Timestamp.from(l.expiresAt()))
        .param("created", Timestamp.from(l.createdAt()))
        .query(this::map)
        .optional();
  }

  public Optional<LinkRecord> byCode(String code) {
    return jdbc.sql("SELECT * FROM links WHERE code=:code")
        .param("code", code)
        .query(this::map)
        .optional();
  }

  public Optional<LinkRecord> byId(UUID id, UUID workspace) {
    return jdbc.sql("SELECT * FROM links WHERE id=:id AND workspace_id=:workspace")
        .param("id", id)
        .param("workspace", workspace)
        .query(this::map)
        .optional();
  }

  public record CountedLink(LinkRecord link, long clicks) {}

  public List<CountedLink> list(UUID workspace, int page, int size) {
    return jdbc.sql(
            "SELECT l.*, (SELECT count(*) FROM click_events c WHERE c.link_id=l.id) AS clicks FROM links l WHERE workspace_id=:workspace ORDER BY created_at DESC,id LIMIT :size OFFSET :offset")
        .param("workspace", workspace)
        .param("size", size)
        .param("offset", (long) page * size)
        .query((rs, n) -> new CountedLink(map(rs, n), rs.getLong("clicks")))
        .list();
  }

  public long count(UUID workspace) {
    return jdbc.sql("SELECT count(*) FROM links WHERE workspace_id=:workspace")
        .param("workspace", workspace)
        .query(Long.class)
        .single();
  }

  public long countClicks(UUID linkId) {
    return jdbc.sql("SELECT count(*) FROM click_events WHERE link_id=:id")
        .param("id", linkId)
        .query(Long.class)
        .single();
  }

  public LinkRecord deactivate(UUID id, UUID workspace) {
    return jdbc.sql(
            "UPDATE links SET active=false,updated_at=now() WHERE id=:id AND workspace_id=:workspace RETURNING *")
        .param("id", id)
        .param("workspace", workspace)
        .query(this::map)
        .single();
  }

  public void audit(UUID actor, UUID link, String action) {
    jdbc.sql("INSERT INTO audit_log(id,actor_id,link_id,action) VALUES(:id,:actor,:link,:action)")
        .param("id", UUID.randomUUID())
        .param("actor", actor)
        .param("link", link)
        .param("action", action)
        .update();
  }

  private LinkRecord map(ResultSet rs, int row) throws SQLException {
    Timestamp expiry = rs.getTimestamp("expires_at");
    return new LinkRecord(
        rs.getObject("id", UUID.class),
        rs.getObject("workspace_id", UUID.class),
        rs.getString("code"),
        rs.getString("name"),
        rs.getString("destination_url"),
        rs.getString("utm_source"),
        rs.getString("utm_medium"),
        rs.getString("utm_campaign"),
        rs.getBoolean("active"),
        expiry == null ? null : expiry.toInstant(),
        rs.getTimestamp("created_at").toInstant());
  }
}
