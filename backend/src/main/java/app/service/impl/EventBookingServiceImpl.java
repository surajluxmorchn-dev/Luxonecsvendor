package app.service.impl;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import app.dao.EventBookingDao;
import app.dao.EventSettingsDao;
import app.dto.EventBookingDto;
import app.service.EventBookingService;

import lombok.RequiredArgsConstructor;

import static app.util.EventServiceSupport.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventBookingServiceImpl implements EventBookingService {

    private final EventBookingDao dao;
    private final EventSettingsDao settings;

    // GET ALL EVENT BOOKINGS

    @Override
    public List<EventBookingDto> list(
            String vendorId,
            String eventId) {

        // Validate vendor
        vendor(settings, vendorId, false);

        // Retrieve booking details
        return dao.findAll(vendorId, eventId)
                .stream()
                .map(booking -> {

                    EventBookingDto dto = copy(
                            booking,
                            new EventBookingDto());

                    dto.setDetails(buildBookingDetails(dto));

                    return dto;
                })
                .toList();
    }

    // BUILD BOOKING DETAILS

    private String buildBookingDetails(EventBookingDto dto) {

        String details = String.join(
                " · ",
                Stream.of(
                        dto.getEventName(),
                        dto.getTicketTier())
                        .filter(Objects::nonNull)
                        .toList());

        if (dto.getNumberOfTickets() != null) {

            details += " ×" + dto.getNumberOfTickets();
        }

        return details;
    }
}