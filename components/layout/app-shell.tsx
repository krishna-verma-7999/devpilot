import { Bot } from "lucide-react"

export function BrandMark() {
  return (
    <span className="flex items-center gap-2 font-semibold">
      <span className="flex size-8 items-center justify-center rounded-lg bg-foreground text-background">
        <Bot className="size-5" />
      </span>
      devPilot
    </span>
  )
}
