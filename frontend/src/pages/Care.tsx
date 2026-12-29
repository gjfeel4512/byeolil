import { useApi, type Summary } from '../api'
import { CareCard } from '../CareCard'
import { Guardians } from './Guardians'
import { History } from './History'

export function Care({ id }: { id: number }) {
  const { data, error, reload } = useApi<Summary>(`/customers/${id}/summary`)
  return (
    <div className="panes">
      <div className="stack">
        <section className="head">
          {data ? <CareCard data={data} reload={reload} /> : error && <p className="error" role="alert">{error}</p>}
          {data?.gap && <p className="note">{data.customer.name}님은 {data.gap.threshold}일 이상 결제가 없으면 안부를 여쭤봐요.</p>}
        </section>
        <Guardians id={id} />
      </div>
      <History id={id} />
    </div>
  )
}
