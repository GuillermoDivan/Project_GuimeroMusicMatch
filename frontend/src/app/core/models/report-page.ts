import { PageResponse } from './page-response';
import { ReportedMessage } from './reported-message';

export interface ReportPage extends PageResponse<ReportedMessage> {
  first: boolean;
  last: boolean;
}
