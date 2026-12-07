import React from "react";
import { useQuery } from "@tanstack/react-query";

import { fetchOneWorkspaceUsage } from "../api";
import { useLocale, useMessages } from "../i18n";
import { formatCount } from "../i18n/formatCount";

/**
 * A workspace's spans in the last 30 days, for the 「近 30 日 span 数」 card of its overview and of its admin detail
 * (prototype `pOverview()`, `aWsDetail()`); 「暂无数据」 when usage is not available.
 */
const RecentSpans: React.FC<{ workspace: string }> = ({ workspace }) => {
  const { usage: messages } = useMessages();
  const { locale } = useLocale();
  const { data, isPending } = useQuery({
    queryKey: ["enterprise", "workspace-usage", workspace],
    queryFn: () => fetchOneWorkspaceUsage(workspace),
    enabled: Boolean(workspace),
  });
  if (isPending) return <>—</>;
  return (
    <>
      {data?.available && data.spans !== null
        ? formatCount(data.spans, locale)
        : messages.noData}
    </>
  );
};

export default RecentSpans;
