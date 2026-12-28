package com.byeolil.card;

import com.byeolil.card.SharedCard.Kind;
import com.byeolil.card.SharedCard.Status;
import com.byeolil.domain.Customer;
import com.byeolil.mapper.CardMapper;
import com.byeolil.mapper.CustomerMapper;
import com.byeolil.mapper.MemberMapper;
import com.byeolil.service.SimulationService;
import com.byeolil.web.ApiException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 가족 카드와 연인 카드. 연결은 상대가 수락해야 시작되고, 권한은 종류마다 다르다.
 * <ul>
 * <li>FAMILY: 부모가 미성년 자녀의 내역을 보고 한도와 사용 중지를 정한다. 자녀가 성인이 되면 이 권한은 모두 사라진다.
 * <li>COUPLE: 함께 쓰는 카드의 내역만 서로 보고 반씩 정산한다. 상대의 카드를 멈추거나 개인 결제를 볼 수 없다.
 * </ul>
 */
@Service
public class CardService {

    private static final int ADULT_AGE = 19; // 태어난 해만 알기 때문에 연 나이로 센다

    public record PaymentView(long id, LocalDateTime paidAt, long amount, String category, String merchant,
                              String declined, boolean settled, String payer, boolean mine) {
    }

    public record EventView(LocalDateTime at, String actor, String message) {
    }

    /** amount는 정산할 금액, receive가 참이면 내가 받을 돈이다. */
    public record Settlement(long amount, boolean receive, int count) {
    }

    /** grownUp이 참이면 자녀가 성인이 되어 부모 권한이 끝난 카드다. */
    public record View(long id, Kind kind, Status status, boolean owner, String other, boolean grownUp,
                       boolean suspended, Long monthlyLimit, long spent, List<PaymentView> payments,
                       List<EventView> events, Settlement settlement) {
    }

    public record Overview(boolean minor, List<View> cards) {
    }

    private final CardMapper cards;
    private final CustomerMapper customers;
    private final MemberMapper members;
    private final SimulationService simulation;

    public CardService(CardMapper cards, CustomerMapper customers, MemberMapper members, SimulationService simulation) {
        this.cards = cards;
        this.customers = customers;
        this.members = members;
        this.simulation = simulation;
    }

    public Overview of(long me) {
        return new Overview(minor(me), cards.open(me).stream().map(c -> view(c, me)).toList());
    }

    /** 상대가 있는지, 몇 살인지 알아낼 수 없도록 초대할 수 없는 이유는 구분해 알려 주지 않는다. */
    @Transactional
    public void invite(long me, Kind kind, String loginId) {
        customers.lock(me);
        if (minor(me)) {
            throw ApiException.conflict("초대는 성인만 할 수 있습니다.");
        }
        if (kind == Kind.COUPLE) {
            requireNoOtherCouple(me, 0);
        }
        MemberMapper.Login partner = members.find(loginId);
        if (partner == null || partner.customerId() == me || minor(partner.customerId()) != (kind == Kind.FAMILY)) {
            throw ApiException.notFound("초대할 수 없는 아이디입니다. 아이디와 나이 조건을 확인해 주세요.");
        }
        String key = key(kind, me, partner.customerId());
        if (cards.insert(new SharedCard(0, kind, me, partner.customerId(), Status.PENDING, false, null), key) == 0) {
            throw ApiException.conflict("이미 초대했거나 연결된 사람입니다.");
        }
        cards.addEvent(cards.findOpen(key).id(), me, simulation.now(), "카드 연결을 초대했어요");
    }

    @Transactional
    public void accept(long me, long cardId) {
        customers.lock(me);
        SharedCard c = lock(me, cardId, Status.PENDING);
        if (c.partnerId() != me) {
            throw ApiException.conflict("초대받은 사람만 수락할 수 있습니다.");
        }
        if (c.kind() == Kind.COUPLE) {
            requireNoOtherCouple(me, cardId);
        }
        cards.activate(cardId);
        cards.addEvent(cardId, me, simulation.now(), "초대를 수락했어요");
    }

    /** 초대 취소와 거절, 연결 해지. 미성년 자녀만 스스로 해지할 수 없다. */
    @Transactional
    public void end(long me, long cardId) {
        SharedCard c = lock(me, cardId, null);
        if (c.status() == Status.ACTIVE && c.kind() == Kind.FAMILY && c.partnerId() == me && minor(me)) {
            throw ApiException.conflict("가족 카드는 부모님이 해지할 수 있습니다.");
        }
        cards.addEvent(cardId, me, simulation.now(), c.status() == Status.ACTIVE ? "연결을 끝냈어요" : "초대를 닫았어요");
        cards.end(cardId);
    }

    /** 모의 결제. 거절된 결제도 남긴다. 거절 사유가 없으면 승인이다. */
    @Transactional
    public String pay(long me, long cardId, long amount, String merchant, String category) {
        SharedCard c = lock(me, cardId, Status.ACTIVE);
        String declined = null;
        if (c.kind() == Kind.FAMILY) {
            if (c.partnerId() != me) {
                throw ApiException.conflict("가족 카드는 자녀만 결제할 수 있습니다.");
            }
            if (minor(me)) {
                declined = c.suspended() ? "사용 중지된 카드"
                        : c.monthlyLimit() != null && spent(c) + amount > c.monthlyLimit() ? "한 달 한도 초과" : null;
            }
        }
        cards.pay(new Payment(0, cardId, me, simulation.now(), amount, category, merchant, declined, false));
        return declined;
    }

    @Transactional
    public void control(long me, long cardId, boolean suspended, Long limit) {
        SharedCard c = lock(me, cardId, Status.ACTIVE);
        if (c.kind() != Kind.FAMILY || c.ownerId() != me || !minor(c.partnerId())) {
            throw ApiException.conflict("미성년 자녀의 가족 카드만 관리할 수 있습니다.");
        }
        cards.control(cardId, suspended, limit);
        if (suspended != c.suspended()) {
            cards.addEvent(cardId, me, simulation.now(), suspended ? "카드 사용을 중지했어요" : "카드를 다시 쓸 수 있게 했어요");
        }
        if (!Objects.equals(limit, c.monthlyLimit())) {
            cards.addEvent(cardId, me, simulation.now(),
                    limit == null ? "한 달 한도를 없앴어요" : "한 달 한도를 %,d원으로 정했어요".formatted(limit));
        }
    }

    /** 돈을 받을 사람이 받았다고 확인하면 끝난다. 화면에서 본 금액과 달라졌으면 처리하지 않는다. */
    @Transactional
    public void settle(long me, long cardId, long expected) {
        SharedCard c = lock(me, cardId, Status.ACTIVE);
        Settlement s = settlement(c, me);
        if (s == null || s.count() == 0) {
            throw ApiException.conflict("정산할 결제가 없습니다.");
        }
        if (!s.receive() && s.amount() > 0) {
            throw ApiException.conflict("돈을 받을 사람이 확인해야 합니다.");
        }
        if (s.amount() != expected) {
            throw ApiException.conflict("그사이 정산 금액이 바뀌었습니다. 다시 확인해 주세요.");
        }
        cards.settle(cardId, simulation.now());
        cards.addEvent(cardId, me, simulation.now(), "%,d원을 받아 정산을 마쳤어요".formatted(expected));
    }

    public static String key(Kind kind, long a, long b) {
        return kind + ":" + Math.min(a, b) + ":" + Math.max(a, b);
    }

    private View view(SharedCard c, long me) {
        boolean owner = c.ownerId() == me;
        if (c.status() == Status.PENDING) {
            // 수락하기 전에는 초대한 쪽에 상대의 이름을 알려 주지 않는다
            return new View(c.id(), c.kind(), c.status(), owner, owner ? members.loginId(c.partnerId()) : name(c.ownerId()),
                    false, false, null, 0, List.of(), List.of(), null);
        }
        boolean grownUp = c.kind() == Kind.FAMILY && !minor(c.partnerId());
        if (grownUp && owner) {
            return new View(c.id(), c.kind(), c.status(), true, name(c.partnerId()), true, false, null, 0, List.of(),
                    List.of(), null);
        }
        return new View(c.id(), c.kind(), c.status(), owner, name(c.other(me)), grownUp, c.suspended() && !grownUp,
                grownUp ? null : c.monthlyLimit(), spent(c),
                cards.payments(c.id(), simulation.now()).stream().map(p -> new PaymentView(p.id(), p.paidAt(), p.amount(),
                        p.category(), p.merchant(), p.declined(), p.settled(), name(p.payerId()), p.payerId() == me)).toList(),
                cards.events(c.id()).stream().map(e -> new EventView(e.at(), name(e.actorId()), e.message())).toList(),
                settlement(c, me));
    }

    private Settlement settlement(SharedCard c, long me) {
        if (c.kind() != Kind.COUPLE) {
            return null;
        }
        List<Payment> open = cards.unsettled(c.id(), simulation.now());
        long net = open.stream().mapToLong(p -> p.payerId() == me ? p.amount() : -p.amount()).sum();
        return new Settlement(Math.abs(net) / 2, net > 0, open.size());
    }

    private long spent(SharedCard c) {
        LocalDateTime now = simulation.now();
        return cards.spent(c.id(), now.toLocalDate().withDayOfMonth(1).atStartOfDay(), now);
    }

    /** 내가 연결된 카드만 잠그고 돌려준다. 남의 카드는 없는 것과 똑같이 답한다. status가 null이면 끝나지 않은 카드 모두. */
    private SharedCard lock(long me, long cardId, Status status) {
        SharedCard c = cards.lock(cardId);
        if (c == null || !c.has(me) || c.status() == Status.ENDED) {
            throw ApiException.notFound("카드를 찾을 수 없습니다.");
        }
        if (status != null && c.status() != status) {
            throw ApiException.conflict("지금 할 수 없는 동작입니다.");
        }
        return c;
    }

    private void requireNoOtherCouple(long me, long exceptCardId) {
        if (cards.open(me).stream().anyMatch(c -> c.kind() == Kind.COUPLE && c.id() != exceptCardId
                && (c.status() == Status.ACTIVE || c.ownerId() == me))) {
            throw ApiException.conflict("연인 카드는 한 사람과만 연결할 수 있습니다. 먼저 있던 연결이나 초대를 끝내 주세요.");
        }
    }

    private boolean minor(long customerId) {
        return simulation.now().getYear() - find(customerId).birthYear() < ADULT_AGE;
    }

    private String name(long customerId) {
        return find(customerId).name();
    }

    private Customer find(long customerId) {
        Customer c = customers.find(customerId);
        if (c == null) {
            throw ApiException.notFound("고객을 찾을 수 없습니다.");
        }
        return c;
    }
}
