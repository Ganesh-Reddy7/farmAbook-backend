package com.farmabook.farmAbook.ai.service;

import com.farmabook.farmAbook.ai.dto.AnswerDTO;
import com.farmabook.farmAbook.ai.dto.AnswerRowDTO;
import com.farmabook.farmAbook.ai.dto.AnswerRowDTO.Kind;
import com.farmabook.farmAbook.ai.enums.Topic;
import com.farmabook.farmAbook.cultivation.dto.InvestmentDTO;
import com.farmabook.farmAbook.cultivation.dto.WorkerDTO;
import com.farmabook.farmAbook.cultivation.service.InvestmentService;
import com.farmabook.farmAbook.cultivation.service.WorkerService;
import com.farmabook.farmAbook.loan.dto.LoanTransactionDTO;
import com.farmabook.farmAbook.loan.service.LoanService;
import com.farmabook.farmAbook.tractor.dto.TractorActivityDTO;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Everything that is open with a worker, a lender or borrower, or a client of the tractor. */
@Component
class PersonAnswers {

    private final WorkerService workers;
    private final InvestmentService investments;
    private final LoanService loans;
    private final TractorAnswers tractor;
    private final QuestionReader reader;

    PersonAnswers(WorkerService workers, InvestmentService investments, LoanService loans, TractorAnswers tractor,
                  QuestionReader reader) {
        this.workers = workers;
        this.investments = investments;
        this.loans = loans;
        this.tractor = tractor;
        this.reader = reader;
    }

    /** Null when the question names nobody in the records. */
    AnswerDTO find(UUID userId, Long farmerId, String question) {
        List<WorkerDTO> hired = workers.getMyWorkers(userId);
        List<LoanTransactionDTO> lent = loans.getLoansByFarmer(userId, farmerId);
        List<TractorActivityDTO> served = tractor.work(userId, farmerId);
        Set<String> people = reader.people(question, Stream.of(hired.stream().map(WorkerDTO::getName),
                        lent.stream().map(LoanTransactionDTO::getSource),
                        served.stream().map(TractorActivityDTO::getClientName))
                .flatMap(Function.identity()).filter(Objects::nonNull).map(String::trim).collect(Collectors.toSet()));
        if (people.isEmpty()) return null;

        List<WorkerDTO> wages = hired.stream().filter(w -> isOne(people, w.getName())).toList();
        List<WorkerDTO> unpaid = wages.stream().filter(w -> !w.isPaymentDone()).toList();
        List<LoanTransactionDTO> open = lent.stream()
                .filter(l -> isOne(people, l.getSource()) && !Boolean.TRUE.equals(l.getIsClosed())).toList();
        List<LoanTransactionDTO> taken = open.stream().filter(l -> !Boolean.TRUE.equals(l.getIsGiven())).toList();
        List<LoanTransactionDTO> given = open.stream().filter(l -> Boolean.TRUE.equals(l.getIsGiven())).toList();
        List<TractorActivityDTO> due = served.stream().filter(a -> isOne(people, a.getClientName())
                && a.getAmountRemaining() != null && a.getAmountRemaining() > 0).toList();

        List<AnswerRowDTO> rows = new ArrayList<>();
        Map<UUID, InvestmentDTO> jobs = unpaid.isEmpty() ? Map.of() : investments.getMyInvestments(userId).stream()
                .collect(Collectors.toMap(InvestmentDTO::getInvestmentId, Function.identity()));
        unpaid.forEach(w -> rows.add(wage(w, jobs.get(w.getInvestmentId()))));
        taken.forEach(l -> rows.add(loan(l, Kind.LOAN_TAKEN)));
        given.forEach(l -> rows.add(loan(l, Kind.LOAN_GIVEN)));
        due.forEach(a -> rows.add(AnswerRowDTO.builder().kind(Kind.TRACTOR).name(a.getClientName())
                .date(a.getActivityDate()).amount(Money.of(a.getAmountRemaining())).build()));
        BigDecimal paid = Money.sum(wages, WorkerDTO::getWage).subtract(Money.sum(unpaid, WorkerDTO::getWage));
        return AnswerDTO.builder().topic(Topic.PERSON).person(String.join(", ", people))
                .paid(wages.isEmpty() ? null : paid).unpaid(Money.sum(unpaid, WorkerDTO::getWage))
                .owed(Money.sum(taken, LoanTransactionDTO::getRemainingPrincipal))
                .owedInterest(Money.sum(taken, LoanTransactionDTO::getCurrentInterest))
                .lent(Money.sum(given, LoanTransactionDTO::getRemainingPrincipal))
                .lentInterest(Money.sum(given, LoanTransactionDTO::getCurrentInterest))
                .due(Money.sum(due, TractorActivityDTO::getAmountRemaining)).rows(rows).build();
    }

    private boolean isOne(Set<String> people, String name) {
        return name != null && people.contains(name.trim());
    }

    private AnswerRowDTO wage(WorkerDTO worker, InvestmentDTO job) {
        var row = AnswerRowDTO.builder().kind(Kind.WAGES).name(worker.getName()).amount(Money.of(worker.getWage()));
        if (job != null) {
            row.cropName(job.getCropName()).cropDisplayName(job.getCropDisplayName())
                    .date(job.getDate() == null ? null : LocalDate.parse(job.getDate()));
        }
        return row.build();
    }

    private AnswerRowDTO loan(LoanTransactionDTO loan, Kind kind) {
        return AnswerRowDTO.builder().kind(kind).name(loan.getSource()).date(loan.getStartDate())
                .amount(Money.of(loan.getRemainingPrincipal())).interest(Money.of(loan.getCurrentInterest())).build();
    }
}
