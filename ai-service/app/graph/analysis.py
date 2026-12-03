"""Real NetworkX graph analytics over a directed, weighted transfer graph."""
import networkx as nx

def analyze(edges, flagged=None, focus=None):
    flagged = set(flagged or [])
    G = nx.DiGraph()
    for e in edges:
        s, t, a = e["source"], e["target"], float(e["amount"])
        if s == t: continue
        if G.has_edge(s, t):
            G[s][t]["amount"] += a; G[s][t]["count"] += 1
        else:
            G.add_edge(s, t, amount=a, count=1)
    patterns, risk = [], {n: 0.0 for n in G.nodes}
    reasons = {n: [] for n in G.nodes}
    def add(n, pts, why):
        risk[n] = min(100.0, risk[n] + pts); reasons[n].append(why)
    # 1. circular transfers (cycles up to length 4)
    for cyc in nx.simple_cycles(G, length_bound=4):
        if len(cyc) >= 2:
            patterns.append({"type": "CIRCULAR_TRANSFER", "accounts": cyc})
            for n in cyc: add(n, 35, "Part of a circular transfer pattern")
    # 2. fan-in / fan-out (mule collectors & distributors)
    for n in G.nodes:
        ind, outd = G.in_degree(n), G.out_degree(n)
        bad_src = [p for p in G.predecessors(n) if p in flagged]
        if ind >= 4:
            patterns.append({"type": "FAN_IN", "accounts": [n], "sources": ind})
            add(n, 25, f"Receives funds from {ind} distinct accounts")
        if bad_src:
            add(n, min(60, 30 * len(bad_src)), "Receives funds from flagged account(s)")
        if outd >= 4:
            patterns.append({"type": "FAN_OUT", "accounts": [n], "targets": outd})
            add(n, 20, f"Distributes funds to {outd} distinct accounts")
        if ind >= 3 and outd >= 1:
            inflow = sum(d["amount"] for _, _, d in G.in_edges(n, data=True))
            outflow = sum(d["amount"] for _, _, d in G.out_edges(n, data=True))
            if inflow > 0 and outflow / inflow > 0.8:
                patterns.append({"type": "PASS_THROUGH", "accounts": [n]})
                add(n, 25, "Rapidly forwards most received funds (mule-like pass-through)")
        hv = sum(d["count"] for _, _, d in list(G.in_edges(n, data=True)) + list(G.out_edges(n, data=True)))
        if hv >= 10: add(n, 15, "High-velocity transfer activity")
    # 3. proximity to flagged accounts
    U = G.to_undirected()
    for f in flagged:
        if f not in G: continue
        risk[f] = max(risk[f], 70.0); reasons[f].append("Account flagged as fraudulent")
        for n, dist in nx.single_source_shortest_path_length(U, f, cutoff=2).items():
            if n != f: add(n, 25 if dist == 1 else 10, f"Within {dist} hop(s) of a flagged account")
    # 4. dense suspicious clusters
    for comp in nx.connected_components(U):
        sub = U.subgraph(comp)
        if len(comp) >= 4 and nx.density(sub) >= 0.5 and any(n in flagged or risk[n] >= 40 for n in comp):
            patterns.append({"type": "DENSE_CLUSTER", "accounts": sorted(comp)})
            for n in comp: add(n, 15, "Member of a highly interconnected suspicious cluster")
    nodes = [{"account": n, "risk_score": round(risk[n], 1), "reasons": reasons[n],
              "in_degree": G.in_degree(n), "out_degree": G.out_degree(n),
              "pagerank": round(pr, 4)} for n, pr in nx.pagerank(G).items()] if G.number_of_nodes() else []
    out = {"nodes": sorted(nodes, key=lambda x: -x["risk_score"]), "patterns": patterns,
           "edges": [{"source": u, "target": v, "amount": d["amount"], "count": d["count"],
                      "suspicious": u in flagged or v in flagged or risk[u] >= 60 or risk[v] >= 60}
                     for u, v, d in G.edges(data=True)]}
    if focus:
        out["focus"] = next((n for n in out["nodes"] if n["account"] == focus), {"account": focus, "risk_score": 0.0, "reasons": []})
    return out
