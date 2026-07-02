package org.example.service;

import org.example.model.Account;
import org.example.model.User;
import org.example.util.QueryHelper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.PropertySource;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@PropertySource("classpath:application.properties")
public class AccountService {
    private final BigDecimal defaultAmount;
    private final BigDecimal transferCommission;
    private final QueryHelper queryHelper;

    public AccountService(@Value("${account.default-amount}") String defaultAmount,
                          @Value("${account.transfer-commission}") String transferCommission,
                          QueryHelper queryHelper) {
        this.defaultAmount = new BigDecimal(defaultAmount).setScale(2, RoundingMode.HALF_EVEN);
        this.transferCommission = new BigDecimal(transferCommission);
        this.queryHelper = queryHelper;
    }

    public Account createAccount(Long userId) {
        return queryHelper.executeInTransaction(session -> {
            User user = session.get(User.class, userId);
            if (user == null) {
                throw new IllegalArgumentException("Пользователя с таким id не существует");
            }
            Account account = new Account(user, defaultAmount);
            session.persist(account);
            return account;
        });
    }

    public void accountClose(Long accountId) {
        queryHelper.executeInTransaction(session -> {
            Account account = session.get(Account.class, accountId);
            User user = account.getUser();
            List<Account> accounts = user.getAccountList();
            if (accounts.size() == 1) {
                throw new IllegalArgumentException("Нельзя закрыть единственный счёт пользователя");
            }
            session.remove(account);
            accounts.remove(account);
            BigDecimal money = account.getAmount();
            Account firstAccount = accounts.getFirst();
            firstAccount.setAmount(firstAccount.getAmount().add(money));
        });
    }

    public void accountDeposit(Long accountId, BigDecimal money) {
        queryHelper.executeInTransaction(session -> {
            Account account = session.get(Account.class, accountId);
            account.setAmount(account.getAmount().add(money));
        });
    }

    public void accountTransfer(Long accountId1, Long accountId2, BigDecimal money) {
        queryHelper.executeInTransaction(session -> {
            Account account1 = session.get(Account.class, accountId1);
            Account account2 = session.get(Account.class, accountId2);
            account1.setAmount(account1.getAmount().subtract(money));
            if (account1.getUser().getId().equals(account2.getUser().getId())) {
                account2.setAmount(account2.getAmount().add(money));
            } else {
                account2.setAmount(account2.getAmount().add(money.multiply(
                        BigDecimal.ONE.subtract(transferCommission)
                )));
            }
        });
    }

    public void accountWithdraw(Long accountId, BigDecimal money) {
        queryHelper.executeInTransaction(session -> {
            Account account = session.get(Account.class, accountId);
            account.setAmount(account.getAmount().subtract(money));
        });
    }
}
