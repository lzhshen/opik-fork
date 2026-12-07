import React, { useState } from "react";
import { Area, AreaChart, XAxis, YAxis } from "recharts";

import { Button } from "@/ui/button";
import { DailySpans } from "../api";
import { useLocale, useMessages } from "../i18n";
import { formatCount } from "../i18n/formatCount";

export const TREND_RANGES = [7, 30, 90] as const;
export type TrendRange = (typeof TREND_RANGES)[number];

const CHART_WIDTH = 900;
const CHART_HEIGHT = 250;

type Point = DailySpans["points"][number];

type DotProps = { cx?: number; cy?: number; payload?: Point };

type Hovered = { point: Point; x: number; y: number };

/** A day of the trend, labelled with its date: pointing at it (or focusing it) shows its number. */
const Day: React.FC<
  DotProps & {
    active: boolean;
    onEnter: (hovered: Hovered) => void;
    onLeave: () => void;
  }
> = ({ cx = 0, cy = 0, payload, active, onEnter, onLeave }) =>
  payload ? (
    <circle
      cx={cx}
      cy={cy}
      r={active ? 5 : 4}
      tabIndex={-1}
      aria-label={payload.date}
      className={active ? "fill-primary" : "fill-transparent"}
      onMouseEnter={() => onEnter({ point: payload, x: cx, y: cy })}
      onFocus={() => onEnter({ point: payload, x: cx, y: cy })}
      onMouseLeave={onLeave}
      onBlur={onLeave}
    />
  ) : null;

/**
 * The platform's spans per day (prototype `trendChart()`): the last 7, 30 or 90 days with their total under the
 * title.
 */
const SpansTrend: React.FC<{
  days: TrendRange;
  onDaysChange: (days: TrendRange) => void;
  data: DailySpans | null | undefined;
}> = ({ days, onDaysChange, data }) => {
  const { usage: messages } = useMessages();
  const { locale } = useLocale();
  const points = data?.available ? data.points : [];
  const [hovered, setHovered] = useState<Hovered | null>(null);
  const [showTable, setShowTable] = useState(false);

  return (
    <section
      aria-labelledby="usage-trend"
      className="rounded border px-4 py-3"
    >
      <div className="flex items-start gap-3">
        <div className="grow">
          <h2 id="usage-trend" className="comet-title-s">
            {messages.trendTitle}
          </h2>
          {data?.available && data.total !== null && (
            <p className="comet-body-xs text-muted-slate">
              {messages.trendTotal
                .replace("{days}", String(data.days))
                .replace("{total}", formatCount(data.total, locale))}
            </p>
          )}
        </div>
        <div className="flex gap-1">
          {TREND_RANGES.map((range) => (
            <Button
              key={range}
              type="button"
              size="sm"
              variant={range === days ? "secondary" : "ghost"}
              aria-pressed={range === days}
              onClick={() => onDaysChange(range)}
            >
              {messages.range.replace("{days}", String(range))}
            </Button>
          ))}
        </div>
        <Button
          type="button"
          size="sm"
          variant="ghost"
          aria-expanded={showTable}
          disabled={points.length === 0}
          onClick={() => setShowTable((shown) => !shown)}
        >
          {showTable ? messages.hideTable : messages.showTable}
        </Button>
      </div>
      {points.length > 0 && (
        // Drawn at a fixed size and scaled to the card through the SVG's viewBox, so it needs no layout measuring.
        <div
          role="img"
          aria-label={messages.trendChart}
          className="relative mt-2 [&_.recharts-wrapper]:!h-auto [&_.recharts-wrapper]:!w-full [&_svg]:h-auto [&_svg]:w-full"
        >
          <AreaChart
            width={CHART_WIDTH}
            height={CHART_HEIGHT}
            data={points}
            margin={{ top: 8, right: 16, left: 8 }}
          >
              <XAxis
                dataKey="date"
                tickFormatter={(date: string) => date.slice(5)}
                tick={{ fontSize: 11 }}
              />
              <YAxis
                tickFormatter={(value: number) => formatCount(value, locale)}
                tick={{ fontSize: 11 }}
                width={64}
              />
              <Area
                type="monotone"
                dataKey="spans"
                stroke="var(--color-primary, #5155f5)"
                fill="var(--color-primary, #5155f5)"
                fillOpacity={0.12}
                isAnimationActive={false}
                dot={(props: DotProps) => (
                  <Day
                    key={props.payload?.date}
                    {...props}
                    active={hovered?.point.date === props.payload?.date}
                    onEnter={setHovered}
                    onLeave={() => setHovered(null)}
                  />
                )}
                activeDot={false}
              />
          </AreaChart>
          {hovered && (
            <div
              role="tooltip"
              className="comet-body-xs pointer-events-none absolute -translate-x-1/2 -translate-y-full whitespace-nowrap rounded border bg-background px-2 py-1 shadow"
              style={{
                left: `${(hovered.x / CHART_WIDTH) * 100}%`,
                top: `${(hovered.y / CHART_HEIGHT) * 100}%`,
              }}
            >
              <div className="text-muted-slate">{hovered.point.date}</div>
              <div className="font-medium">
                {hovered.point.spans.toLocaleString("en-US")}
              </div>
            </div>
          )}
        </div>
      )}
      {data !== undefined && points.length === 0 && (
        <p className="comet-body-s py-10 text-center text-muted-slate">
          {messages.noData}
        </p>
      )}
      {showTable && points.length > 0 && (
        <div className="mt-2 max-h-52 overflow-y-auto">
          <table className="comet-body-s w-full">
            <thead>
              <tr className="text-left text-muted-slate">
                <th className="py-1 font-medium">{messages.columnDate}</th>
                <th className="py-1 text-right font-medium">
                  {messages.columnSpans}
                </th>
              </tr>
            </thead>
            <tbody>
              {[...points].reverse().map(({ date, spans }) => (
                <tr key={date} className="border-t">
                  <td className="py-1">{date}</td>
                  <td className="py-1 text-right">
                    {spans.toLocaleString("en-US")}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
};

export default SpansTrend;
