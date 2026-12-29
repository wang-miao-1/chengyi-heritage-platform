package com.chengyi.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.chengyi.common.BizException;
import com.chengyi.dto.BookingSlotRequest;
import com.chengyi.dto.BookingSlotVO;
import com.chengyi.dto.BookingVO;
import com.chengyi.dto.CreateBookingRequest;
import com.chengyi.entity.Booking;
import com.chengyi.entity.BookingSlot;
import com.chengyi.entity.User;
import com.chengyi.mapper.BookingMapper;
import com.chengyi.mapper.BookingSlotMapper;
import com.chengyi.mapper.UserMapper;
import com.chengyi.security.CurrentUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BookingService {
    public static final String PENDING = "PENDING";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELLED = "CANCELLED";

    private final BookingSlotMapper slotMapper;
    private final BookingMapper bookingMapper;
    private final UserMapper userMapper;
    private final MasterService masterService;
    private final ApplicationEventPublisher eventPublisher;

    public BookingService(BookingSlotMapper slotMapper, BookingMapper bookingMapper,
                          UserMapper userMapper, MasterService masterService,
                          ApplicationEventPublisher eventPublisher) {
        this.slotMapper = slotMapper;
        this.bookingMapper = bookingMapper;
        this.userMapper = userMapper;
        this.masterService = masterService;
        this.eventPublisher = eventPublisher;
    }

    public List<BookingSlotVO> availableSlots(Long masterUserId) {
        requireBookableMaster(masterUserId);
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        return slotMapper.selectList(Wrappers.<BookingSlot>lambdaQuery()
                        .eq(BookingSlot::getMasterUserId, masterUserId)
                        .ge(BookingSlot::getSlotDate, today)
                        .orderByAsc(BookingSlot::getSlotDate)
                        .orderByAsc(BookingSlot::getStartTime))
                .stream()
                .filter(slot -> slot.getBooked() < slot.getCapacity())
                .filter(slot -> slot.getSlotDate().isAfter(today) || slot.getStartTime().isAfter(now))
                .map(this::toSlotVO)
                .toList();
    }

    public List<BookingSlotVO> mySlots(CurrentUser currentUser) {
        requireSlotManager(currentUser);
        return slotMapper.selectList(Wrappers.<BookingSlot>lambdaQuery()
                        .eq(BookingSlot::getMasterUserId, currentUser.id())
                        .orderByDesc(BookingSlot::getSlotDate)
                        .orderByAsc(BookingSlot::getStartTime))
                .stream().map(this::toSlotVO).toList();
    }

    @Transactional
    public BookingSlotVO createSlot(CurrentUser currentUser, BookingSlotRequest request) {
        requireSlotManager(currentUser);
        validateSlotRequest(request, null);
        if ("MASTER".equals(currentUser.role())) {
            requireBookableMaster(currentUser.id());
        }
        slotMapper.lockMaster(currentUser.id());
        ensureNoOverlap(currentUser.id(), request, null);
        BookingSlot slot = new BookingSlot();
        slot.setMasterUserId(currentUser.id());
        applySlotRequest(slot, request);
        slot.setBooked(0);
        slotMapper.insert(slot);
        return toSlotVO(slot);
    }

    @Transactional
    public BookingSlotVO updateSlot(Long slotId, CurrentUser currentUser, BookingSlotRequest request) {
        requireSlotManager(currentUser);
        slotMapper.lockMaster(currentUser.id());
        BookingSlot slot = slotMapper.lockSlot(slotId);
        if (slot == null) {
            throw new BizException(404, "预约时段不存在");
        }
        if (!currentUser.id().equals(slot.getMasterUserId())) {
            throw new BizException(403, "只能管理自己的可约时段");
        }
        validateSlotRequest(request, slot);
        ensureNoOverlap(currentUser.id(), request, slotId);
        boolean scheduleChanged = !slot.getSlotDate().equals(request.slotDate())
                || !slot.getStartTime().equals(request.startTime())
                || !slot.getEndTime().equals(request.endTime());
        if (slot.getBooked() > 0 && scheduleChanged) {
            throw new BizException(409, "已有预约的时段不能调整日期或时间");
        }
        if (request.capacity() < slot.getBooked()) {
            throw new BizException(409, "容量不能小于当前已预约人数");
        }
        applySlotRequest(slot, request);
        slotMapper.updateEditableFields(slot.getId(), slot.getSlotDate(), slot.getStartTime(),
                slot.getEndTime(), slot.getCapacity());
        return toSlotVO(slot);
    }

    @Transactional
    public void deleteSlot(Long slotId, CurrentUser currentUser) {
        requireSlotManager(currentUser);
        BookingSlot slot = requireOwnedSlot(slotId, currentUser.id());
        Long bookingCount = bookingMapper.selectCount(Wrappers.<Booking>lambdaQuery()
                .eq(Booking::getSlotId, slot.getId()));
        if (bookingCount != null && bookingCount > 0) {
            throw new BizException(409, "已有预约记录的时段不能删除，可保留作为历史记录");
        }
        slotMapper.deleteById(slotId);
    }

    @Transactional
    public BookingVO createBooking(Long userId, CreateBookingRequest request) {
        BookingSlot slot = slotMapper.lockSlot(request.slotId());
        if (slot == null) {
            throw new BizException(404, "预约时段不存在");
        }
        requireBookableMaster(slot.getMasterUserId());
        if (userId.equals(slot.getMasterUserId())) {
            throw new BizException(400, "不能预约自己的时段");
        }
        if (!LocalDateTime.of(slot.getSlotDate(), slot.getStartTime()).isAfter(LocalDateTime.now())) {
            throw new BizException(409, "该时段已开始，无法预约");
        }
        Long duplicate = bookingMapper.selectCount(Wrappers.<Booking>lambdaQuery()
                .eq(Booking::getUserId, userId)
                .eq(Booking::getSlotId, slot.getId()));
        if (duplicate != null && duplicate > 0) {
            throw new BizException(409, "已预约过该时段，请勿重复下单");
        }
        if (slotMapper.increaseBooked(slot.getId()) != 1) {
            throw new BizException(409, "该时段已约满，请选择其他时段");
        }
        Booking booking = new Booking();
        booking.setUserId(userId);
        booking.setSlotId(slot.getId());
        booking.setStatus(PENDING);
        booking.setRemark(request.remark() == null ? null : request.remark().trim());
        try {
            bookingMapper.insert(booking);
        } catch (DuplicateKeyException ex) {
            throw new BizException(409, "已预约过该时段，请勿重复下单");
        }
        eventPublisher.publishEvent(new UserNotificationEvent(
                slot.getMasterUserId(), "BOOKING", "收到新的预约",
                "有学习者预约了你的传承时段，请及时确认。", "BOOKING", booking.getId()));
        return toBookingVOs(List.of(booking)).get(0);
    }

    public List<BookingVO> myBookings(Long userId) {
        return toBookingVOs(bookingMapper.selectList(Wrappers.<Booking>lambdaQuery()
                .eq(Booking::getUserId, userId)
                .orderByDesc(Booking::getId)));
    }

    public List<BookingVO> masterSchedule(CurrentUser currentUser) {
        requireSlotManager(currentUser);
        List<Long> slotIds = slotMapper.selectList(Wrappers.<BookingSlot>lambdaQuery()
                        .eq(BookingSlot::getMasterUserId, currentUser.id()))
                .stream().map(BookingSlot::getId).toList();
        if (slotIds.isEmpty()) {
            return List.of();
        }
        return toBookingVOs(bookingMapper.selectList(Wrappers.<Booking>lambdaQuery()
                .in(Booking::getSlotId, slotIds)
                .orderByDesc(Booking::getId)));
    }

    @Transactional
    public BookingVO confirm(Long bookingId, CurrentUser currentUser) {
        Booking booking = requireBooking(bookingId);
        requireMasterPermission(booking, currentUser);
        LocalDateTime now = LocalDateTime.now();
        int updated = bookingMapper.update(null, Wrappers.<Booking>lambdaUpdate()
                .eq(Booking::getId, bookingId)
                .eq(Booking::getStatus, PENDING)
                .set(Booking::getStatus, CONFIRMED)
                .set(Booking::getConfirmedAt, now));
        if (updated != 1) {
            throw new BizException(409, "仅待确认预约可以确认");
        }
        eventPublisher.publishEvent(new UserNotificationEvent(
                booking.getUserId(), "BOOKING", "预约已确认",
                "传承人已确认你的预约，请按时参加。", "BOOKING", bookingId));
        return toBookingVOs(List.of(requireBooking(bookingId))).get(0);
    }

    @Transactional
    public BookingVO complete(Long bookingId, CurrentUser currentUser) {
        Booking booking = requireBooking(bookingId);
        requireMasterPermission(booking, currentUser);
        LocalDateTime now = LocalDateTime.now();
        int updated = bookingMapper.update(null, Wrappers.<Booking>lambdaUpdate()
                .eq(Booking::getId, bookingId)
                .eq(Booking::getStatus, CONFIRMED)
                .set(Booking::getStatus, COMPLETED)
                .set(Booking::getCompletedAt, now));
        if (updated != 1) {
            throw new BizException(409, "仅已确认预约可以完成");
        }
        eventPublisher.publishEvent(new UserNotificationEvent(
                booking.getUserId(), "BOOKING", "预约已完成",
                "本次传承交流已完成，感谢你的参与。", "BOOKING", bookingId));
        return toBookingVOs(List.of(requireBooking(bookingId))).get(0);
    }

    @Transactional
    public BookingVO cancel(Long bookingId, CurrentUser currentUser) {
        Booking booking = requireBooking(bookingId);
        BookingSlot slot = slotMapper.selectById(booking.getSlotId());
        boolean isOwner = currentUser.id().equals(booking.getUserId());
        boolean isMaster = slot != null && currentUser.id().equals(slot.getMasterUserId())
                && ("MASTER".equals(currentUser.role()) || "ADMIN".equals(currentUser.role()));
        boolean isAdmin = "ADMIN".equals(currentUser.role());
        if (!isOwner && !isMaster && !isAdmin) {
            throw new BizException(403, "无权取消该预约");
        }
        LocalDateTime now = LocalDateTime.now();
        int updated = bookingMapper.update(null, Wrappers.<Booking>lambdaUpdate()
                .eq(Booking::getId, bookingId)
                .in(Booking::getStatus, PENDING, CONFIRMED)
                .set(Booking::getStatus, CANCELLED)
                .set(Booking::getCancelledAt, now)
                .set(Booking::getCancelledBy, currentUser.id()));
        if (updated != 1) {
            throw new BizException(409, "当前状态不能取消");
        }
        slotMapper.decreaseBooked(booking.getSlotId());
        Long recipientId = isOwner && slot != null ? slot.getMasterUserId() : booking.getUserId();
        eventPublisher.publishEvent(new UserNotificationEvent(
                recipientId, "BOOKING", "预约已取消",
                "一项传承预约已取消，请查看预约详情。", "BOOKING", bookingId));
        return toBookingVOs(List.of(requireBooking(bookingId))).get(0);
    }

    private void validateSlotRequest(BookingSlotRequest request, BookingSlot existing) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new BizException(400, "结束时间必须晚于开始时间");
        }
        LocalDateTime start = LocalDateTime.of(request.slotDate(), request.startTime());
        if (existing == null && !start.isAfter(LocalDateTime.now())) {
            throw new BizException(400, "新时段开始时间必须晚于当前时间");
        }
        if (existing != null && existing.getBooked() == 0 && !start.isAfter(LocalDateTime.now())) {
            throw new BizException(400, "未预约时段的开始时间必须晚于当前时间");
        }
    }

    private void ensureNoOverlap(Long masterUserId, BookingSlotRequest request, Long excludedSlotId) {
        Long count = slotMapper.selectCount(Wrappers.<BookingSlot>lambdaQuery()
                .eq(BookingSlot::getMasterUserId, masterUserId)
                .eq(BookingSlot::getSlotDate, request.slotDate())
                .ne(excludedSlotId != null, BookingSlot::getId, excludedSlotId)
                .lt(BookingSlot::getStartTime, request.endTime())
                .gt(BookingSlot::getEndTime, request.startTime()));
        if (count != null && count > 0) {
            throw new BizException(409, "该时段与已有时段重叠");
        }
    }

    private void applySlotRequest(BookingSlot slot, BookingSlotRequest request) {
        slot.setSlotDate(request.slotDate());
        slot.setStartTime(request.startTime());
        slot.setEndTime(request.endTime());
        slot.setCapacity(request.capacity());
    }

    private BookingSlot requireOwnedSlot(Long slotId, Long masterUserId) {
        BookingSlot slot = slotMapper.selectById(slotId);
        if (slot == null) {
            throw new BizException(404, "预约时段不存在");
        }
        if (!masterUserId.equals(slot.getMasterUserId())) {
            throw new BizException(403, "只能管理自己的可约时段");
        }
        return slot;
    }

    private void requireSlotManager(CurrentUser currentUser) {
        if (!"MASTER".equals(currentUser.role()) && !"ADMIN".equals(currentUser.role())) {
            throw new BizException(403, "仅传承人或管理员可管理预约");
        }
    }

    private void requireBookableMaster(Long masterUserId) {
        masterService.approvedApplication(masterUserId);
        User master = userMapper.selectById(masterUserId);
        if (master == null || !"MASTER".equals(master.getRole()) || !"ACTIVE".equals(master.getStatus())) {
            throw new BizException(404, "传承人不存在或已停用");
        }
    }

    private Booking requireBooking(Long bookingId) {
        Booking booking = bookingMapper.selectById(bookingId);
        if (booking == null) {
            throw new BizException(404, "预约不存在");
        }
        return booking;
    }

    private void requireMasterPermission(Booking booking, CurrentUser currentUser) {
        BookingSlot slot = slotMapper.selectById(booking.getSlotId());
        boolean isAdmin = "ADMIN".equals(currentUser.role());
        boolean isMaster = slot != null && currentUser.id().equals(slot.getMasterUserId())
                && "MASTER".equals(currentUser.role());
        if (!isAdmin && !isMaster) {
            throw new BizException(403, "仅该时段传承人或管理员可处理预约");
        }
    }

    private BookingSlotVO toSlotVO(BookingSlot slot) {
        return new BookingSlotVO(slot.getId(), slot.getMasterUserId(), slot.getSlotDate(),
                slot.getStartTime(), slot.getEndTime(), slot.getCapacity(), slot.getBooked(),
                slot.getCapacity() - slot.getBooked(), slot.getCreatedAt());
    }

    private List<BookingVO> toBookingVOs(List<Booking> bookings) {
        if (bookings.isEmpty()) {
            return List.of();
        }
        Map<Long, BookingSlot> slots = slotMapper.selectBatchIds(bookings.stream()
                        .map(Booking::getSlotId).distinct().toList()).stream()
                .collect(Collectors.toMap(BookingSlot::getId, Function.identity()));
        Set<Long> userIds = bookings.stream().map(Booking::getUserId).collect(Collectors.toSet());
        slots.values().stream().map(BookingSlot::getMasterUserId).forEach(userIds::add);
        Map<Long, String> names = userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname));
        List<BookingVO> result = new ArrayList<>();
        for (Booking booking : bookings) {
            BookingSlot slot = slots.get(booking.getSlotId());
            result.add(new BookingVO(booking.getId(), booking.getUserId(), names.get(booking.getUserId()),
                    booking.getSlotId(), slot == null ? null : slot.getMasterUserId(),
                    slot == null ? null : names.get(slot.getMasterUserId()),
                    slot == null ? null : slot.getSlotDate(), slot == null ? null : slot.getStartTime(),
                    slot == null ? null : slot.getEndTime(), booking.getStatus(), booking.getRemark(),
                    booking.getCreatedAt(), booking.getConfirmedAt(), booking.getCancelledAt(),
                    booking.getCompletedAt()));
        }
        return result;
    }
}
