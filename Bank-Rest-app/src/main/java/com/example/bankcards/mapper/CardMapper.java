package com.example.bankcards.mapper;

import com.example.bankcards.dto.card.CardDetailsResponse;
import com.example.bankcards.dto.card.CardResponse;
import com.example.bankcards.entity.Card;
import com.example.bankcards.util.CardNumberUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;

import java.util.List;

@Mapper(componentModel = "spring", uses = {CardNumberUtils.class})
public interface CardMapper {


    @Mapping(target = "maskedCardNumber", source = "cardNumberHash", qualifiedByName = "maskHash")
    CardResponse toResponse(Card card);

    @Mapping(target = "fullCardNumber", ignore = true)
    @Mapping(source = "owner.username", target = "ownerUsername")
    @Mapping(source = "createdAt", target = "createdAt")
    CardDetailsResponse toDetailResponse(Card card);

    List<CardResponse> toResponseList(List<Card> cards);

    default Page<CardResponse> toResponsePage(Page<Card> page) {
        List<CardResponse> content = toResponseList(page.getContent());
        return new PageImpl<>(content, page.getPageable(), page.getTotalElements());
    }

}
