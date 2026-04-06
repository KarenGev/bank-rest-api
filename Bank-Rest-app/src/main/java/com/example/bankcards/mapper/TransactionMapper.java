package com.example.bankcards.mapper;

import com.example.bankcards.dto.card.TransferResponse;
import com.example.bankcards.entity.Transaction;
import com.example.bankcards.util.CardNumberUtils;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;


@Mapper(componentModel = "spring", uses = {CardNumberUtils.class})
public interface TransactionMapper {

    @Mapping(source = "transactionUuid", target = "transactionId")
    @Mapping(source = "createdAt", target = "timestamp")
    @Mapping(source = "fromCard.cardNumberHash", target = "fromCardMasked",
            qualifiedByName = "maskHash")
    @Mapping(source = "toCard.cardNumberHash", target = "toCardMasked",
            qualifiedByName = "maskHash")
    TransferResponse toTransferResponse(Transaction transaction);

}
