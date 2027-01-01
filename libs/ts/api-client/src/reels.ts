// Czytelne nazwy dla typów z contracts/openapi/reels.yaml. Pliku reels.generated.ts nie edytuj:
//
//   pnpm --filter @reels/api-client generate
//
// CI generuje go od nowa i nie przepuszcza różnicy.

import type { components } from './reels.generated'

type Schemas = components['schemas']

export type FiltersResponse = Schemas['FiltersResponse']
export type ImportRequest = Schemas['ImportRequest']
export type ImportResponse = Schemas['ImportResponse']
export type LoginRequest = Schemas['LoginRequest']
export type NoteResponse = Schemas['NoteResponse']
export type PauseResponse = Schemas['PauseResponse']
export type QueueResponse = Schemas['QueueResponse']
export type ReelOrder = Schemas['ReelOrder']
export type ReelPageResponse = Schemas['PageReelSummaryResponse']
export type ReelResponse = Schemas['ReelResponse']
export type ReelSource = Schemas['ReelSource']
export type ReelStatus = Schemas['ReelStatus']
export type ReelSummaryResponse = Schemas['ReelSummaryResponse']
export type SectionResponse = Schemas['SectionResponse']
export type SubmitItemResponse = Schemas['SubmitItemResponse']
export type SubmitReelsRequest = Schemas['SubmitReelsRequest']
export type SubmitReelsResponse = Schemas['SubmitReelsResponse']
