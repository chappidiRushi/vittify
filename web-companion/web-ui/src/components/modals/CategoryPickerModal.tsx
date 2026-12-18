import { useEffect, useMemo, useState } from 'react'
import { InputText } from 'primereact/inputtext'
import { Check, ChevronDown, ChevronRight, Search, Sparkles } from 'lucide-react'
import type { CompanionCategoryDto, CompanionSubcategoryDto } from '../../types/companion'
import { resolveCategoryVisual, resolveSubcategoryChipVisual } from '../../utils/categoryVisuals'
import { CategoryBadge } from '../financial/CategoryBadge'
import { VittifyDialog } from '../overlays/VittifyDialog'
import { SegmentedList, SegmentedListItem, resolveListPosition } from '../ui/SegmentedList'
import { VittifyButton } from '../ui/VittifyButton'

interface CategoryPickerModalProps {
  open: boolean
  categories: CompanionCategoryDto[]
  selectedCategory: string
  selectedSubcategory?: string | null
  allowClear?: boolean
  onSelect: (category: string, subcategory: string) => void
  onClose: () => void
}

/**
 * Android-style Category & Subcategory Picker modeled on Android's CategorySelectionSheet:
 * search bar, quick suggestion chips, expandable category cards with Android icons,
 * and nested colored subcategory chips with icons.
 */
export function CategoryPickerModal({
  open,
  categories,
  selectedCategory,
  selectedSubcategory,
  allowClear = false,
  onSelect,
  onClose,
}: CategoryPickerModalProps) {
  const [searchQuery, setSearchQuery] = useState('')
  const [expandedCatId, setExpandedCatId] = useState<number | null>(null)

  useEffect(() => {
    if (!open) return
    setSearchQuery('')
    const current = categories.find(
      (c) => c.name.toLowerCase() === selectedCategory.trim().toLowerCase(),
    )
    setExpandedCatId(current?.id ?? null)
  }, [categories, open, selectedCategory])

  const query = searchQuery.trim().toLowerCase()

  const filteredCategories = useMemo(() => {
    if (!query) return categories
    return categories.filter((cat) => {
      if (cat.name.toLowerCase().includes(query)) return true
      if (cat.description?.toLowerCase().includes(query)) return true
      return cat.subcategories.some((sub) => sub.name.toLowerCase().includes(query))
    })
  }, [categories, query])

  const quickSuggestions = useMemo(() => {
    if (!query) return []
    const hits: Array<{
      category: CompanionCategoryDto
      subcategory: CompanionSubcategoryDto | null
    }> = []
    for (const cat of categories) {
      for (const sub of cat.subcategories) {
        if (sub.name.toLowerCase().includes(query)) {
          hits.push({ category: cat, subcategory: sub })
        }
      }
      if (cat.name.toLowerCase().includes(query)) {
        hits.push({ category: cat, subcategory: null })
      }
    }
    return hits.slice(0, 10)
  }, [categories, query])

  const choose = (catName: string, subName: string) => {
    onSelect(catName, subName)
    onClose()
  }

  return (
    <VittifyDialog
      open={open}
      onClose={onClose}
      title="Select Category"
      description="Pick a category or tap a subcategory chip—just like Android."
      maxWidthPx={620}
    >
      <div className="flex max-h-[75dvh] flex-col gap-3 overflow-hidden p-5">
        {/* Search bar */}
        <div className="relative">
          <Search
            className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[var(--text-muted)]"
            aria-hidden="true"
          />
          <InputText
            autoFocus
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search categories, Coffee, Cab, Groceries..."
            aria-label="Search categories and subcategories"
            className="vittify-input w-full !pl-10"
          />
        </div>

        {/* Matching Suggestions Horizontal Strip */}
        {quickSuggestions.length > 0 && (
          <div className="space-y-1.5">
            <span className="v-type-caption block font-semibold text-[var(--text-muted)]">
              Matching Suggestions
            </span>
            <div className="flex flex-wrap gap-1.5">
              {quickSuggestions.map((hit) => {
                const visual = hit.subcategory
                  ? resolveSubcategoryChipVisual(
                      hit.subcategory.name,
                      hit.category.name,
                      hit.subcategory.iconName,
                      hit.subcategory.color,
                    )
                  : resolveCategoryVisual(hit.category.name, undefined, {
                      iconName: hit.category.iconName,
                      hexColor: hit.category.color,
                    })
                return (
                  <button
                    key={`${hit.category.id}-${hit.subcategory?.id ?? 'cat'}`}
                    type="button"
                    onClick={() => choose(hit.category.name, hit.subcategory?.name ?? '')}
                    className="v-tactile v-squircle inline-flex min-h-9 cursor-pointer items-center gap-2 rounded-full border border-[var(--border-hairline)] bg-[var(--surface-container)] px-3 py-1 text-xs font-semibold text-[var(--text-primary)] hover:bg-[var(--surface-high)]"
                  >
                    <CategoryBadge
                      icon={visual.icon}
                      iconSrc={visual.iconSrc}
                      accentColor={visual.hexColor}
                      brandFill={visual.brandFill}
                      tone={visual.tone}
                      size="xs"
                    />
                    <span>{hit.subcategory ? hit.subcategory.name : hit.category.name}</span>
                    {hit.subcategory && (
                      <span className="text-[11px] font-normal text-[var(--text-muted)]">
                        · {hit.category.name}
                      </span>
                    )}
                  </button>
                )
              })}
            </div>
          </div>
        )}

        {/* Expandable Android-style Category Tree */}
        <div className="min-h-0 flex-1 overflow-y-auto pr-1">
          {filteredCategories.length === 0 ? (
            <div className="v-squircle flex flex-col items-center gap-2 rounded-[var(--radius-large)] bg-[var(--surface-container)] p-6 text-center">
              <Sparkles className="h-6 w-6 text-[var(--accent-primary)]" aria-hidden="true" />
              <p className="v-type-compact m-0 text-[var(--text-secondary)]">
                No matching category for &ldquo;{searchQuery.trim()}&rdquo;.
              </p>
              {searchQuery.trim() && (
                <VittifyButton
                  variant="tonal"
                  size="compact"
                  onClick={() => choose(searchQuery.trim(), '')}
                >
                  Use &ldquo;{searchQuery.trim()}&rdquo;
                </VittifyButton>
              )}
            </div>
          ) : (
            <SegmentedList>
              {filteredCategories.map((cat, idx) => {
                const catVisual = resolveCategoryVisual(cat.name, undefined, {
                  iconName: cat.iconName,
                  hexColor: cat.color,
                })
                const isSelectedCat =
                  cat.name.toLowerCase() === selectedCategory.trim().toLowerCase()
                const matchingSubs = query
                  ? cat.subcategories.filter((s) => s.name.toLowerCase().includes(query))
                  : cat.subcategories
                const shownSubs =
                  query && matchingSubs.length > 0 ? matchingSubs : cat.subcategories
                const isExpanded =
                  (query.length > 0 && matchingSubs.length > 0) || expandedCatId === cat.id

                return (
                  <SegmentedListItem
                    key={cat.id}
                    position={resolveListPosition(idx, filteredCategories.length)}
                    selected={isSelectedCat}
                    className="overflow-hidden"
                  >
                    <div className="flex items-center justify-between gap-3 px-4 py-3">
                      <button
                        type="button"
                        onClick={() => {
                          if (cat.subcategories.length === 0) {
                            choose(cat.name, '')
                          } else if (isExpanded && !query) {
                            choose(cat.name, '')
                          } else {
                            setExpandedCatId(cat.id)
                          }
                        }}
                        className="flex min-w-0 flex-1 cursor-pointer items-center gap-3 border-0 bg-transparent p-0 text-left"
                      >
                        <CategoryBadge
                          icon={catVisual.icon}
                          iconSrc={catVisual.iconSrc}
                          accentColor={cat.color || catVisual.hexColor}
                          brandFill={catVisual.brandFill}
                          tone={catVisual.tone}
                          size="default"
                        />
                        <div className="min-w-0 flex-1">
                          <div className="flex items-center gap-2">
                            <span className="v-type-title-row truncate text-[var(--text-primary)]">
                              {cat.name}
                            </span>
                            {isSelectedCat && !selectedSubcategory && (
                              <Check
                                className="h-4 w-4 shrink-0 text-[var(--accent-primary)]"
                                aria-hidden="true"
                              />
                            )}
                          </div>
                          <p className="v-type-caption m-0 truncate text-[var(--text-secondary)]">
                            {cat.description || `${cat.subcategories.length} subcategories`}
                          </p>
                        </div>
                      </button>

                      {cat.subcategories.length > 0 && (
                        <button
                          type="button"
                          aria-label={isExpanded ? `Collapse ${cat.name}` : `Expand ${cat.name}`}
                          aria-expanded={isExpanded}
                          onClick={() => setExpandedCatId(isExpanded ? null : cat.id)}
                          className="v-tactile inline-flex h-9 w-9 shrink-0 cursor-pointer items-center justify-center rounded-[12px] border-0 bg-[var(--surface-high)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]"
                        >
                          {isExpanded ? (
                            <ChevronDown className="h-4 w-4" aria-hidden="true" />
                          ) : (
                            <ChevronRight className="h-4 w-4" aria-hidden="true" />
                          )}
                        </button>
                      )}
                    </div>

                    {isExpanded && shownSubs.length > 0 && (
                      <div className="flex flex-wrap gap-1.5 border-t border-[var(--border-hairline)] bg-[var(--surface-low)] px-4 py-3">
                        <button
                          type="button"
                          onClick={() => choose(cat.name, '')}
                          className={[
                            'v-tactile v-squircle inline-flex min-h-9 cursor-pointer items-center gap-1.5 rounded-full border px-3 text-xs font-semibold transition-colors',
                            isSelectedCat && !selectedSubcategory
                              ? 'border-[var(--accent-primary)] bg-[color-mix(in_oklab,var(--accent-primary)_18%,var(--surface-high))] text-[var(--accent-primary)]'
                              : 'border-[var(--border-hairline)] bg-[var(--surface-container)] text-[var(--text-secondary)] hover:bg-[var(--surface-high)] hover:text-[var(--text-primary)]',
                          ].join(' ')}
                        >
                          <span>General ({cat.name})</span>
                        </button>

                        {shownSubs.map((sub) => {
                          const subVisual = resolveSubcategoryChipVisual(
                            sub.name,
                            cat.name,
                            sub.iconName,
                            sub.color,
                          )
                          const isSubSelected =
                            isSelectedCat &&
                            selectedSubcategory?.trim().toLowerCase() === sub.name.toLowerCase()
                          return (
                            <button
                              key={sub.id}
                              type="button"
                              onClick={() => choose(cat.name, sub.name)}
                              className={[
                                'v-tactile v-squircle inline-flex min-h-9 cursor-pointer items-center gap-1.5 rounded-full border px-2.5 py-1 text-xs font-semibold transition-colors',
                                isSubSelected
                                  ? 'border-[var(--accent-primary)] bg-[color-mix(in_oklab,var(--accent-primary)_18%,var(--surface-high))] text-[var(--accent-primary)]'
                                  : 'border-[var(--border-hairline)] bg-[var(--surface-container)] text-[var(--text-primary)] hover:bg-[var(--surface-high)]',
                              ].join(' ')}
                            >
                              <CategoryBadge
                                icon={subVisual.icon}
                                iconSrc={subVisual.iconSrc}
                                accentColor={sub.color || subVisual.hexColor}
                                brandFill={subVisual.brandFill}
                                tone={subVisual.tone}
                                size="xs"
                              />
                              <span>{sub.name}</span>
                            </button>
                          )
                        })}
                      </div>
                    )}
                  </SegmentedListItem>
                )
              })}
            </SegmentedList>
          )}
        </div>

        <div className="flex items-center justify-between gap-2 pt-1">
          {allowClear ? (
            <VittifyButton
              variant="tonal"
              size="compact"
              onClick={() => choose('', '')}
            >
              Keep Existing
            </VittifyButton>
          ) : (
            <span />
          )}
          <VittifyButton variant="tonal" size="compact" onClick={onClose}>
            Cancel
          </VittifyButton>
        </div>
      </div>
    </VittifyDialog>
  )
}
