package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.jpa.daos.StyleColorwayDao;
import com.familiemunshi.jpa.daos.StyleDao;
import com.familiemunshi.jpa.repositories.ColorwayRepository;
import com.familiemunshi.jpa.repositories.StyleColorwayRepository;
import com.familiemunshi.jpa.repositories.StyleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** Style → Colorways links. The colorways themselves are edited through /colorways. */
@Service
@RequiredArgsConstructor
@Transactional
public class StyleColorwayService {

    private final StyleRepository styles;
    private final ColorwayRepository colorways;
    private final StyleColorwayRepository links;

    /** Colorway ids of a style, in the style's order. */
    @Transactional(readOnly = true)
    public List<UUID> idsOf(String code) {
        return links.findAllByStyleIdOrderByPositionAscCreatedAtAsc(style(code).getId()).stream()
                .map(StyleColorwayDao::getColorwayId).toList();
    }

    /** Adds colorways to the end of the style's list; already linked ones are skipped. */
    public List<UUID> add(String code, List<UUID> ids) {
        StyleDao s = style(code);
        Set<UUID> have = new HashSet<>(idsOf(code));
        int next = links.maxPosition(s.getId()) + 1;
        for (UUID id : new LinkedHashSet<>(ids)) {
            if (have.contains(id)) continue;
            if (!colorways.existsById(id)) throw new ResourceNotFoundException("colorwayNotFound", id);
            links.save(StyleColorwayDao.builder().styleId(s.getId()).colorwayId(id).position(next++).build());
        }
        links.flush();
        return idsOf(code);
    }

    public List<UUID> remove(String code, UUID colorwayId) {
        links.deleteById(new StyleColorwayDao.Key(style(code).getId(), colorwayId));
        links.flush();
        return idsOf(code);
    }

    /** New order; must name every linked colorway exactly once. */
    public List<UUID> reorder(String code, List<UUID> ids) {
        StyleDao s = style(code);
        List<StyleColorwayDao> rows = links.findAllByStyleIdOrderByPositionAscCreatedAtAsc(s.getId());
        Set<UUID> have = new HashSet<>(rows.stream().map(StyleColorwayDao::getColorwayId).toList());
        if (ids.size() != have.size() || !have.equals(new HashSet<>(ids))) {
            throw new BadRequestException("styleColorwayOrderMismatch");
        }
        Map<UUID, Integer> rank = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) rank.put(ids.get(i), i);
        rows.forEach(r -> r.setPosition(rank.get(r.getColorwayId())));
        links.saveAllAndFlush(rows);
        return idsOf(code);
    }

    /** style number → colorway ids, for every style. */
    @Transactional(readOnly = true)
    public Map<String, List<UUID>> all() {
        Map<String, List<UUID>> out = new LinkedHashMap<>();
        for (Object[] row : links.allLinks()) {
            out.computeIfAbsent((String) row[0], k -> new ArrayList<>()).add(UUID.fromString((String) row[1]));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<String> stylesOf(UUID colorwayId) {
        return links.stylesOf(colorwayId);
    }

    private StyleDao style(String code) {
        return styles.findByStyleNumber(code).orElseThrow(() -> new ResourceNotFoundException("styleNotFound", code));
    }
}
