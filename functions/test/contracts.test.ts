/**
 * Contract tests: each callable's response has exactly the key paths of
 * its fixture in `contracts/`, which the Android client's tests also read.
 *
 * The real handlers run through `CallableFunction.run` with Plaid and
 * Firestore faked. The fakes populate every optional field the handlers
 * read and return one element per list, so every nullable and nested key
 * shows up in the output. Separate cases omit Plaid's optional fields to
 * pin that nullable keys stay present (as `null`) rather than vanishing.
 */

import {readdirSync} from "node:fs";
import {fileURLToPath} from "node:url";

import type {CallableRequest} from "firebase-functions/v2/https";
import {describe, expect, it, vi} from "vitest";

import createLinkTokenContract from "../../contracts/createLinkToken.json";
import disconnectInstitutionContract from "../../contracts/disconnectInstitution.json";
import exchangePublicTokenContract from "../../contracts/exchangePublicToken.json";
import listInstitutionsContract from "../../contracts/listInstitutions.json";
import syncTransactionsContract from "../../contracts/syncTransactions.json";
import * as callables from "../src/index";
import {
  createLinkToken,
  disconnectInstitution,
  exchangePublicToken,
  listInstitutions,
  syncTransactions,
} from "../src/index";
import {keyPaths} from "./keyPaths";

const {fakeItemsCollection, fakeItemRef, fakePlaid} = vi.hoisted(() => {
  const itemDoc = {
    accessToken: "access-sandbox-1",
    itemId: "item-1",
    institutionId: "ins_109508",
    institutionName: "First Platypus Bank",
    createdAt: {seconds: 0, nanoseconds: 0},
  };
  const plaidTransaction = (id: string) => ({
    transaction_id: id,
    account_id: "acc-1",
    amount: 12.5,
    iso_currency_code: "USD",
    date: "2024-03-15",
    name: "Blue Bottle Coffee",
    merchant_name: "Blue Bottle",
    pending: false,
    category: ["Food and Drink", "Coffee Shop"],
  });
  return {
    fakeItemsCollection: () => ({
      get: async () => ({docs: [{data: () => itemDoc}]}),
    }),
    fakeItemRef: () => ({
      get: async () => ({exists: true, data: () => itemDoc}),
      set: async () => undefined,
      delete: async () => undefined,
    }),
    fakePlaid: {
      linkTokenCreate: async () => ({data: {link_token: "link-sandbox-1"}}),
      itemPublicTokenExchange: async () => ({
        data: {access_token: "access-sandbox-1", item_id: "item-1"},
      }),
      accountsGet: async () => ({
        data: {
          accounts: [
            {
              account_id: "acc-1",
              name: "Plaid Checking",
              mask: "0000",
              type: "depository",
              subtype: "checking",
              balances: {
                available: 100.5,
                current: 110.25,
                iso_currency_code: "USD",
              },
            },
          ],
        },
      }),
      transactionsSync: async () => ({
        data: {
          added: [plaidTransaction("tx-added")],
          modified: [plaidTransaction("tx-modified")],
          removed: [{transaction_id: "tx-removed"}],
          next_cursor: "cursor-1",
          has_more: false,
        },
      }),
      itemRemove: async () => ({data: {}}),
    },
  };
});

vi.mock("../src/plaid", () => ({
  PLAID_SECRETS: [],
  getPlaidClient: () => fakePlaid,
}));

vi.mock("../src/firestore", () => ({
  itemRef: fakeItemRef,
  itemsCollection: fakeItemsCollection,
}));

/**
 * Builds a signed-in callable request carrying `data`.
 */
function signedInRequest<T>(data: T): CallableRequest<T> {
  return {auth: {uid: "uid-1"}, data} as unknown as CallableRequest<T>;
}

/**
 * Returns the key paths of `output` as the client receives it: JSON
 * encoding drops `undefined`-valued keys, so an optional field the
 * handler forgets to default to `null` goes missing.
 */
function wireKeyPaths(output: unknown): string[] {
  return keyPaths(JSON.parse(JSON.stringify(output)));
}

/**
 * Runs each callable with a valid signed-in request. Keyed by callable
 * export name, which is also its fixture's file name.
 */
const runs: Record<string, () => Promise<unknown>> = {
  createLinkToken: () => createLinkToken.run(signedInRequest({})),
  disconnectInstitution: () =>
    disconnectInstitution.run(signedInRequest({itemId: "item-1"})),
  exchangePublicToken: () =>
    exchangePublicToken.run(
      signedInRequest({
        publicToken: "public-sandbox-1",
        institutionId: "ins_109508",
        institutionName: "First Platypus Bank",
      }),
    ),
  listInstitutions: () => listInstitutions.run(signedInRequest({})),
  syncTransactions: () =>
    syncTransactions.run(signedInRequest({itemId: "item-1", cursor: null})),
};

const contracts: Record<string, unknown> = {
  createLinkToken: createLinkTokenContract,
  disconnectInstitution: disconnectInstitutionContract,
  exchangePublicToken: exchangePublicTokenContract,
  listInstitutions: listInstitutionsContract,
  syncTransactions: syncTransactionsContract,
};

describe("callable responses match contracts/", () => {
  it.each(Object.keys(runs))("%s", async (callable) => {
    const output = await runs[callable]();

    expect(wireKeyPaths(output)).toEqual(keyPaths(contracts[callable]));
  });

  it("every exported callable has a fixture and a run, and vice versa", () => {
    const contractsDir = fileURLToPath(
      new URL("../../contracts", import.meta.url),
    );
    const fixtures = readdirSync(contractsDir)
      .filter((file) => file.endsWith(".json"))
      .map((file) => file.replace(/\.json$/, ""))
      .sort();

    expect(Object.keys(callables).sort()).toEqual(fixtures);
    expect(Object.keys(runs).sort()).toEqual(fixtures);
    expect(Object.keys(contracts).sort()).toEqual(fixtures);
  });

  it("listInstitutions keeps optional account keys when Plaid omits them", async () => {
    vi.spyOn(fakePlaid, "accountsGet").mockResolvedValueOnce({
      data: {
        accounts: [
          {
            account_id: "acc-1",
            name: "Plaid Checking",
            type: "depository",
            balances: {},
          },
        ],
      },
    } as never);

    const output = await runs.listInstitutions();

    expect(wireKeyPaths(output)).toEqual(keyPaths(listInstitutionsContract));
  });

  it("syncTransactions keeps optional transaction keys when Plaid omits them", async () => {
    const bare = {
      transaction_id: "tx-bare",
      account_id: "acc-1",
      amount: 1,
      date: "2024-03-15",
      name: "Unknown",
      pending: false,
    };
    vi.spyOn(fakePlaid, "transactionsSync").mockResolvedValueOnce({
      data: {
        added: [bare],
        modified: [bare],
        removed: [{transaction_id: "tx-removed"}],
        next_cursor: "cursor-1",
        has_more: false,
      },
    } as never);

    const output = await runs.syncTransactions();

    expect(wireKeyPaths(output)).toEqual(keyPaths(syncTransactionsContract));
  });
});

describe("keyPaths", () => {
  const contract = {outer: [{inner: {leaf: 1, other: null}}], top: "x"};

  it("flattens nested objects and arrays into key paths", () => {
    expect(keyPaths(contract)).toEqual([
      "outer",
      "outer[].inner",
      "outer[].inner.leaf",
      "outer[].inner.other",
      "top",
    ]);
  });

  it("differs when a nested key is missing", () => {
    const missing = {outer: [{inner: {leaf: 1}}], top: "x"};

    expect(keyPaths(missing)).not.toEqual(keyPaths(contract));
  });

  it("differs when an extra key is present", () => {
    const extra = {outer: [{inner: {leaf: 1, other: null}}], top: "x", more: 2};

    expect(keyPaths(extra)).not.toEqual(keyPaths(contract));
  });

  it("ignores values", () => {
    const otherValues = {outer: [{inner: {leaf: "a", other: 2}}], top: null};

    expect(keyPaths(otherValues)).toEqual(keyPaths(contract));
  });

  it("rejects an empty array", () => {
    expect(() => keyPaths({outer: []})).toThrow(/outer/);
  });
});
