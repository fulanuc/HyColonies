# Visão aérea

Implementação própria do HyColonies. A referência externa foi usada só para ver quais APIs do motor 0.8.3 entram no resultado.

## APIs do servidor 0.8.3

- `SetServerCamera(ClientCameraView, locked, ServerCameraSettings)`: liga ou desliga a câmera controlada pelo servidor.
- `ServerCameraSettings`: posição, rotação, cursor, primeira pessoa e item na mão.
- `PositionType.Custom` com `position`: posição absoluta no mundo, sem seguir o corpo.
- `AttachedToType.None`: a câmera não fica presa ao jogador.
- `RotationType.Custom` com pitch para baixo: vista de cima.
- `hideHeldItem`: esconde a mão, o braço e o item segurado.
- `isFirstPerson = false`: mantém o corpo do jogador visível de cima.
- `CameraManager.resetCamera`: devolve a câmera normal ao sair.
- `Invulnerable`: componente do motor para o corpo não levar dano enquanto a sessão está ativa.
- `SetFlyCameraMode` existe, mas é o modo de voo do próprio jogador, não uma câmera solta. Não foi usado.

A câmera aérea anterior era presa ao jogador e deslocada até a âncora. Agora a posição é absoluta sobre a âncora.

## Controles

O painel move a âncora e a câmera para norte, sul, leste e oeste, sobe e desce a câmera, gira o prédio, troca o diagrama e a variante, confirma e cancela.

## Saída

Confirmar, cancelar, trocar o cane, dano e desconexão restauram a câmera. No reload do mundo a sessão em memória some; a câmera do cliente volta ao entrar de novo se o servidor mandar o reset. Não há persistência da sessão.

## Limites

O cliente pode ignorar `hideHeldItem` ou a posição absoluta. O corpo fica imóvel só se o jogador não andar; a câmera não bloqueia o movimento do corpo por conta própria. A proteção de dano depende do componente `Invulnerable`.
