package com.familiemunshi.service;

import com.familiemunshi.common.exceptions.BadRequestException;
import com.familiemunshi.common.exceptions.ConflictException;
import com.familiemunshi.common.exceptions.ResourceNotFoundException;
import com.familiemunshi.http.dtos.requests.BranchBoxRequests.*;
import com.familiemunshi.http.dtos.responses.BranchBoxResponses.*;
import com.familiemunshi.jpa.daos.BoxItemDao;
import com.familiemunshi.jpa.daos.BranchBoxDao;
import com.familiemunshi.jpa.daos.StockMoveDao;
import com.familiemunshi.jpa.repositories.BoxItemRepository;
import com.familiemunshi.jpa.repositories.BranchBoxRepository;
import com.familiemunshi.jpa.repositories.BranchRepository;
import com.familiemunshi.jpa.repositories.StockMoveRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Branch boxes and their stock. Every change writes a ledger row; moves lock
 * the box row, so two people taking the last piece cannot both succeed.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class BranchBoxService {

    private static final Map<String, Integer> SIGN = Map.of("PUT_IN", 1, "RETURN", 1, "DELIVERY", -1, "TAKE_OUT", -1);

    private final BranchBoxRepository boxes;
    private final BoxItemRepository items;
    private final StockMoveRepository moves;
    private final BranchRepository branches;
    private final UserDisplayNameService userNames;
    private final StyleService styleService;

    @Transactional(readOnly = true)
    public List<BoxResponse> list(UUID branchId) {
        List<BranchBoxDao> rows = boxes.findAllByBranchIdOrderByCreatedAtAsc(branchId);
        Map<UUID, List<BoxItemDao>> byBox = items.findAllByBoxIdIn(rows.stream().map(BranchBoxDao::getId).toList())
                .stream().collect(Collectors.groupingBy(BoxItemDao::getBoxId));
        return rows.stream().map(b -> toResponse(b, byBox.getOrDefault(b.getId(), List.of()))).toList();
    }

    public BoxResponse create(BoxRequest r, UUID actorId) {
        if (r.branchId() == null || r.code() == null || r.code().isBlank()) throw new BadRequestException("boxCodeRequired");
        if (!branches.existsById(r.branchId())) throw new ResourceNotFoundException("branchNotFound", r.branchId());
        String code = r.code().trim();
        if (boxes.codeTaken(r.branchId(), code, null)) throw new ConflictException("boxCodeTaken", new Object[]{code});
        BranchBoxDao dao = BranchBoxDao.builder().id(UUID.randomUUID()).branchId(r.branchId()).code(code)
                .name(trim(r.name())).note(trim(r.note())).createdBy(userNames.nameOf(actorId)).build();
        return toResponse(boxes.saveAndFlush(dao), List.of());
    }

    public BoxResponse update(UUID id, BoxRequest r) {
        BranchBoxDao dao = find(id);
        if (r.code() != null) {
            String code = r.code().trim();
            if (code.isEmpty()) throw new BadRequestException("boxCodeRequired");
            if (boxes.codeTaken(dao.getBranchId(), code, id)) throw new ConflictException("boxCodeTaken", new Object[]{code});
            dao.setCode(code);
        }
        if (r.name() != null) dao.setName(r.name().trim());
        if (r.note() != null) dao.setNote(r.note().trim());
        return toResponse(boxes.saveAndFlush(dao), items.findAllByBoxIdIn(List.of(id)));
    }

    /**
     * Only an empty box can be deleted. Its ledger stays: the database sets
     * stock_moves.box_id to NULL and box_code still names the box (V38).
     */
    public void delete(UUID id) {
        BranchBoxDao dao = boxes.lockById(id).orElseThrow(() -> new ResourceNotFoundException("boxNotFound", id));
        long pieces = items.piecesInBox(id);
        if (pieces > 0) throw new ConflictException("boxNotEmpty", new Object[]{dao.getCode(), pieces});
        boxes.delete(dao);
    }

    @Transactional(readOnly = true)
    public List<StockMoveResponse> moves(UUID boxId) {
        find(boxId);
        return moves.findAllByBoxIdOrderByMovedAtAsc(boxId).stream().map(BranchBoxService::toResponse).toList();
    }

    public BoxResponse move(StockMoveRequest r, UUID actorId) {
        BranchBoxDao box = boxes.lockById(r.boxId()).orElseThrow(() -> new ResourceNotFoundException("boxNotFound", r.boxId()));
        apply(box, r.articleId().trim(), r.colorway().trim(), r.size().trim(), SIGN.get(r.reason()) * r.qty(),
                r.reason(), trim(r.reference()), userNames.nameOf(actorId));
        return toResponse(box, items.findAllByBoxIdIn(List.of(box.getId())));
    }

    /** Takes the pieces from the boxes holding the SKU, fullest first; returns what could not be found. */
    public DeliveryResponse deliver(DeliveryRequest r, UUID actorId) {
        String style = r.articleId().trim(), colorway = r.colorway().trim(), size = r.size().trim();
        // Lock in id order (no deadlocks), then read the quantities under the lock.
        List<UUID> holderIds = items.findAllByStyleNumberAndColorwayAndSizeOrderByQtyDesc(style, colorway, size).stream()
                .map(BoxItemDao::getBoxId).sorted().toList();
        Map<UUID, BranchBoxDao> locked = new HashMap<>();
        holderIds.forEach(id -> boxes.lockById(id).ifPresent(b -> locked.put(id, b)));
        String by = userNames.nameOf(actorId);
        int left = r.qty();
        for (BoxItemDao item : items.findAllByStyleNumberAndColorwayAndSizeOrderByQtyDesc(style, colorway, size)) {
            if (left == 0) break;
            BranchBoxDao box = locked.get(item.getBoxId());
            if (box == null) continue;
            int take = Math.min(item.getQty(), left);
            apply(box, style, colorway, size, -take, "DELIVERY", trim(r.reference()), by);
            left -= take;
        }
        return new DeliveryResponse(r.qty() - left, left);
    }

    /** Delivered order: every line that is a style SKU takes its pieces out of the boxes. */
    public OrderDeliveryResponse deliverOrder(OrderDeliveryRequest r, UUID actorId) {
        int taken = 0, shortQty = 0, unmatched = 0;
        for (OrderLine line : r.lines()) {
            var hit = styleService.findSku(line.code());
            if (hit.isEmpty() || !(hit.get().sku() instanceof Map<?, ?> sku)
                    || !(sku.get("colorway") instanceof String colorway) || !(sku.get("size") instanceof String size)
                    || colorway.isBlank() || size.isBlank()) {
                unmatched++;
                continue;
            }
            DeliveryResponse d = deliver(new DeliveryRequest(hit.get().articleId(), colorway, size, line.qty(),
                    r.reference()), actorId);
            taken += d.taken();
            shortQty += d.shortQty();
        }
        return new OrderDeliveryResponse(taken, shortQty, unmatched);
    }

    @Transactional(readOnly = true)
    public StyleStockResponse stockOf(String style) {
        Map<String, Integer> bySku = new TreeMap<>();
        items.findAllByStyleNumber(style).forEach(i ->
                bySku.merge(i.getStyleNumber() + "|" + i.getColorway() + "|" + i.getSize(), i.getQty(), Integer::sum));
        return new StyleStockResponse(style, bySku, bySku.values().stream().mapToLong(Integer::longValue).sum());
    }

    /** Pieces of a style left in any box (style delete is refused while > 0). */
    @Transactional(readOnly = true)
    public long piecesOf(String style) {
        return items.piecesOf(style);
    }

    private void apply(BranchBoxDao box, String style, String colorway, String size, int delta, String reason,
                       String reference, String by) {
        BoxItemDao.Key key = new BoxItemDao.Key(box.getId(), style, colorway, size);
        BoxItemDao item = items.findById(key).orElse(null);
        int have = item == null ? 0 : item.getQty();
        if (have + delta < 0) {
            throw new ConflictException("notEnoughStock", new Object[]{box.getCode(), have, style, colorway, size});
        }
        if (have + delta == 0) {
            if (item != null) items.delete(item);
        } else if (item == null) {
            items.save(BoxItemDao.builder().boxId(box.getId()).styleNumber(style).colorway(colorway).size(size)
                    .qty(delta).build());
        } else {
            item.setQty(have + delta);
        }
        moves.save(StockMoveDao.builder().id(UUID.randomUUID()).boxId(box.getId()).boxCode(box.getCode()).branchId(box.getBranchId())
                .styleNumber(style).colorway(colorway).size(size).qty(delta).reason(reason).reference(reference)
                .movedBy(by).build());
        items.flush();
    }

    private BranchBoxDao find(UUID id) {
        return boxes.findById(id).orElseThrow(() -> new ResourceNotFoundException("boxNotFound", id));
    }

    private static String trim(String v) {
        return v == null ? "" : v.trim();
    }

    private static BoxResponse toResponse(BranchBoxDao b, List<BoxItemDao> rows) {
        List<BoxItemResponse> list = rows.stream()
                .sorted(Comparator.comparing(BoxItemDao::getStyleNumber).thenComparing(BoxItemDao::getColorway)
                        .thenComparing(BoxItemDao::getSize))
                .map(i -> new BoxItemResponse(i.getStyleNumber(), i.getColorway(), i.getSize(), i.getQty())).toList();
        return new BoxResponse(b.getId(), b.getBranchId(), b.getCode(), b.getName(), b.getNote(), list,
                b.getCreatedAt(), b.getCreatedBy());
    }

    private static StockMoveResponse toResponse(StockMoveDao m) {
        return new StockMoveResponse(m.getId(), m.getBoxId(), m.getBoxCode(), m.getBranchId(), m.getStyleNumber(),
                m.getColorway(), m.getSize(), m.getQty(), m.getReason(), m.getReference(), m.getMovedAt(), m.getMovedBy());
    }
}
