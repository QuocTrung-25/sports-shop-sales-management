package com.sportstore.order;

import org.springframework.data.jpa.repository.JpaRepository;

interface SepayCheckoutRepository extends JpaRepository<SepayCheckoutSession, String> {}
