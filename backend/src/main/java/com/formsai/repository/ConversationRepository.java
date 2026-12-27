package com.formsai.repository;

import static com.formsai.repository.Sql.enumValue;
import static com.formsai.repository.Sql.instant;
import static com.formsai.repository.Sql.name;
import static com.formsai.repository.Sql.timestamp;
import static com.formsai.repository.Sql.uuid;

import com.formsai.model.chat.ChatIntent;
import com.formsai.model.chat.Conversation;
import com.formsai.model.chat.Message;
import com.formsai.model.chat.Message.PublishedForm;
import com.formsai.pagination.KeysetCursor;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ConversationRepository {

    private static final String CONVERSATION_COLUMNS = "id, user_id, title, created_at, updated_at";

    private static final RowMapper<Conversation> CONVERSATION_MAPPER = (row, index) -> new Conversation(
            uuid(row, "id"), uuid(row, "user_id"), row.getString("title"), instant(row, "created_at"), instant(row, "updated_at"));

    private static final RowMapper<Message> MESSAGE_MAPPER = (row, index) -> new Message(
            uuid(row, "id"), uuid(row, "conversation_id"), enumValue(row, "role", Message.Role.class),
            row.getString("content"), enumValue(row, "intent", ChatIntent.class), publishedForm(row),
            uuid(row, "sheet_action_id"), instant(row, "created_at"));

    private final JdbcTemplate jdbc;

    public ConversationRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(Conversation conversation) {
        jdbc.update("INSERT INTO conversations (" + CONVERSATION_COLUMNS + ") VALUES (?, ?, ?, ?, ?)",
                conversation.id(), conversation.userId(), conversation.title(),
                timestamp(conversation.createdAt()), timestamp(conversation.updatedAt()));
    }

    public void update(Conversation conversation) {
        jdbc.update("UPDATE conversations SET title = ?, updated_at = ? WHERE id = ?",
                conversation.title(), timestamp(conversation.updatedAt()), conversation.id());
    }

    public boolean deleteOwned(UUID id, UUID userId) {
        return jdbc.update("DELETE FROM conversations WHERE id = ? AND user_id = ?", id, userId) > 0;
    }

    public Optional<Conversation> findById(UUID id) {
        return jdbc.query("SELECT " + CONVERSATION_COLUMNS + " FROM conversations WHERE id = ?", CONVERSATION_MAPPER, id)
                .stream().findFirst();
    }

    public List<Conversation> listByUser(UUID userId, int limit, KeysetCursor before) {
        String select = "SELECT " + CONVERSATION_COLUMNS + " FROM conversations WHERE user_id = ?";
        String order = " ORDER BY updated_at DESC, id DESC LIMIT ?";
        return before == null
                ? jdbc.query(select + order, CONVERSATION_MAPPER, userId, limit)
                : jdbc.query(select + " AND (updated_at, id) < (?, ?)" + order, CONVERSATION_MAPPER,
                        userId, timestamp(before.timestamp()), before.id(), limit);
    }

    public void insertMessage(Message message) {
        jdbc.update("""
                INSERT INTO messages (id, conversation_id, role, content, intent, created_form_id, sheet_action_id, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                message.id(), message.conversationId(), message.role().name(), message.content(), name(message.intent()),
                message.publishedForm() == null ? null : message.publishedForm().createdFormId(),
                message.sheetActionId(), timestamp(message.createdAt()));
    }

    public void updateMessageIntent(UUID messageId, ChatIntent intent) {
        jdbc.update("UPDATE messages SET intent = ? WHERE id = ?", intent.name(), messageId);
    }

    public List<Message> listMessages(UUID conversationId, int limit, KeysetCursor before) {
        String select = """
                SELECT m.id, m.conversation_id, m.role, m.content, m.intent, m.created_at, m.created_form_id, m.sheet_action_id,
                       v.schema ->> 'title' AS form_title, v.version_number, cf.responder_url, cf.edit_url
                FROM messages m
                LEFT JOIN created_forms cf ON cf.id = m.created_form_id AND cf.status = 'CREATED'
                LEFT JOIN form_versions v ON v.id = cf.version_id
                WHERE m.conversation_id = ?""";
        String order = " ORDER BY m.created_at DESC, m.id DESC LIMIT ?";
        return before == null
                ? jdbc.query(select + order, MESSAGE_MAPPER, conversationId, limit)
                : jdbc.query(select + " AND (m.created_at, m.id) < (?, ?)" + order, MESSAGE_MAPPER,
                        conversationId, timestamp(before.timestamp()), before.id(), limit);
    }

    private static PublishedForm publishedForm(ResultSet row) throws SQLException {
        String responderUrl = row.getString("responder_url");
        String editUrl = row.getString("edit_url");
        String title = row.getString("form_title");
        int versionNumber = row.getInt("version_number");
        if (responderUrl == null || editUrl == null || versionNumber == 0) {
            return null;
        }
        return new PublishedForm(uuid(row, "created_form_id"), title == null ? "" : title, versionNumber, responderUrl, editUrl);
    }
}
