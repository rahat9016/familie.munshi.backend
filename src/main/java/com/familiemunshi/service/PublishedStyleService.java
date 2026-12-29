package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.jpa.daos.PlmFileDao;
import com.familiemunshi.jpa.daos.PublishedStyleDao;
import com.familiemunshi.jpa.repositories.PublishedStyleRepository;
import com.familiemunshi.jpa.repositories.StyleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/** "Product Launched" styles for the website: the admin writes them, anyone reads them. */
@Service
@Transactional
@RequiredArgsConstructor
public class PublishedStyleService {

    private final PublishedStyleRepository published;
    private final StyleRepository styles;
    private final PlmImageService images;
    private final PlmFileService files;
    private final ObjectMapper objectMapper;

    @SuppressWarnings("unchecked")
    public Map<String, Object> publish(String number, Map<String, Object> data) {
        if (!styles.existsByStyleNumber(number)) throw new ResourceNotFoundException("styleNotFound", number);
        Map<String, Object> stored = (Map<String, Object>) images.encodeTree(data);
        stored.put("number", number);
        PublishedStyleDao dao = published.findById(number)
                .orElseGet(() -> PublishedStyleDao.builder().styleNumber(number).build());
        dao.setData(stored);
        return (Map<String, Object>) images.decodeTree(published.saveAndFlush(dao).getData());
    }

    public void unpublish(String number) {
        published.findById(number).ifPresent(published::delete);
    }

    /** Newest first. */
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> list() {
        return published.findAllByOrderByPublishedAtDesc().stream()
                .map(p -> (Map<String, Object>) withVideoPaths(images.decodeTree(p.getData()), p.getStyleNumber()))
                .toList();
    }

    /** "video:<id>" → "video:<style>/<id>", the public file route the website loads it from. */
    private static Object withVideoPaths(Object node, String number) {
        return switch (node) {
            case Map<?, ?> map -> {
                Map<String, Object> out = new java.util.LinkedHashMap<>();
                map.forEach((k, v) -> out.put(String.valueOf(k), withVideoPaths(v, number)));
                yield out;
            }
            case List<?> list -> list.stream().map(v -> withVideoPaths(v, number)).toList();
            case String text when text.startsWith("video:") && !text.contains("/") ->
                    "video:" + number + "/" + text.substring("video:".length());
            case null, default -> node;
        };
    }

    /** A file (e.g. a video) the published style refers to — nothing else is served publicly. */
    @Transactional(readOnly = true)
    public PlmFileDao referencedFile(String number, String fileId) {
        PublishedStyleDao dao = published.findById(number)
                .orElseThrow(() -> new ResourceNotFoundException("styleNotFound", number));
        String json = objectMapper.writeValueAsString(dao.getData());
        if (!json.contains("\"video:" + fileId + "\"") && !json.contains("\"" + fileId + "\"")) {
            throw new ResourceNotFoundException("plmFileNotFound", fileId);
        }
        return files.get(fileId);
    }
}
