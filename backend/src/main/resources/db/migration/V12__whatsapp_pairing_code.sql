-- Pareamento sem câmera: WPPConnect suporta o mesmo fluxo "Vincular com
-- número de telefone" nativo do WhatsApp, que troca o QR Code por um código
-- alfanumérico digitado manualmente no app. `pairing_phone_number` guarda o
-- número usado no pedido (para o refresh-qr repetir o mesmo modo sem exigir
-- reenviar o número); `phone_pairing_code` é o código retornado para exibir
-- ao usuário.
ALTER TABLE whatsapp_instances ADD COLUMN pairing_phone_number varchar(20);
ALTER TABLE whatsapp_instances ADD COLUMN phone_pairing_code varchar(20);
