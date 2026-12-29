package com.sportstore.support;

import java.security.Principal;
import java.util.List;

import com.sportstore.support.OrderSupportService.Conversation;
import com.sportstore.support.OrderSupportService.History;
import com.sportstore.support.OrderSupportService.Message;
import com.sportstore.user.UserAccount;
import com.sportstore.user.UserAccountRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class OrderSupportRestController {
    private final OrderSupportService support;
    private final UserAccountRepository accounts;

    public OrderSupportRestController(OrderSupportService support, UserAccountRepository accounts) {
        this.support = support;
        this.accounts = accounts;
    }

    @GetMapping("/orders/{id}/messages")
    public History buyerHistory(@PathVariable Long id, Principal principal) {
        return support.history(accountId(principal), id, false);
    }

    @PostMapping("/orders/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public Message buyerSend(@PathVariable Long id, @RequestBody MessageRequest request, Principal principal) {
        return support.send(accountId(principal), id, false, request.content());
    }

    @GetMapping("/seller/order-support")
    public List<Conversation> staffInbox(Principal principal) {
        return support.inbox(accountId(principal));
    }

    @GetMapping("/seller/order-support/{id}/messages")
    public History staffHistory(@PathVariable Long id, Principal principal) {
        return support.history(accountId(principal), id, true);
    }

    @PostMapping("/seller/order-support/{id}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public Message staffSend(@PathVariable Long id, @RequestBody MessageRequest request, Principal principal) {
        return support.send(accountId(principal), id, true, request.content());
    }

    private Long accountId(Principal principal) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return accounts.findByUsername(principal.getName()).filter(UserAccount::isEnabled)
                .map(UserAccount::getId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> supportError(ResponseStatusException exception) {
        return ResponseEntity.status(exception.getStatusCode()).body(exception.getBody());
    }

    public record MessageRequest(String content) {}
}
