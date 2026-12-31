package com.farmabook.farmAbook.booking.service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What providers do outside of the bookings, so that farmers cannot book it as free time. Implemented by the modules
 * that know such work.
 */
public interface OtherWork {

    /** The code of the service that needs the same machines. */
    String serviceType();

    /** By provider, without the work that comes from bookings. Providers without machines there can be missing. */
    Map<UUID, Machines> find(Collection<UUID> providerIds, LocalDateTime from, LocalDateTime to);

    /** @param owned how many the provider has, also those not offered as a service */
    record Machines(int owned, List<Job> jobs) {

        static final Machines NONE = new Machines(0, List.of());

        /** So many of the offered machines are missing then. Machines that are not offered do other work first. */
        int missing(int offered, LocalDateTime from, LocalDateTime to) {
            long busy = jobs.stream().filter(job -> job.start().isBefore(to) && job.end().isAfter(from))
                    .map(Job::machineId).distinct().count();
            return Math.max(0, (int) busy - Math.max(0, owned - offered));
        }
    }

    record Job(Object machineId, LocalDateTime start, LocalDateTime end) {
    }
}
